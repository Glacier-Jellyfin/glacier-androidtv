#!/usr/bin/env python3
"""
Makes the short samples the playback check plays (core/player/src/main/assets/
playback-check), the Dolby Vision samples of DolbyVisionBaseLayerTest
(core/player/src/androidTest/assets) and the bitstreams of Iec61937PackerTest
(core/player/src/test/resources/iec61937) with the SHA-256 of what ffmpeg's
spdif muxer makes of them. Needs ffmpeg with libx264, libx265, libsvtav1 and
libvpx, and dovi_tool (https://github.com/quietvoid/dovi_tool; DOVI_TOOL or
on the PATH).

The Dolby Vision samples of the check carry real RPUs from dovi_tool's test
assets (core/player/src/test/resources/dolby-vision), profile 7 also an
enhancement layer, single track as on UHD Blu-ray remuxes; the pictures
themselves are test patterns. The samples of DolbyVisionProfile7Test only
declare their profile through the configuration record (dvcC), as Media3 and
Jellyfin read it.

ffmpeg's DTS encoder writes only the core, so dts-hd.mka (DTS-HD MA 5.1) is put
together here: each core frame ffmpeg makes of the noise is followed by an
extension substream (ETSI TS 102 114) with one lossless XLL asset, written by
[dts_hd] from the same noise at 16 bit. It is the simplest form the format
allows: one channel set, coded on its own rather than as a residual against the
core, without prediction, decorrelation or downmix, and Rice codes. FFmpeg
decodes it bit for bit; it was not made with, or checked against, a DTS encoder.

    python3 scripts/media/make-playback-samples.py
"""
import binascii
import hashlib
import os
import struct
import subprocess
import tempfile

ROOT = os.path.join(os.path.dirname(__file__), "..", "..", "core", "player", "src")
CHECK = os.path.join(ROOT, "main", "assets", "playback-check")
TEST = os.path.join(ROOT, "androidTest", "assets")
IEC = os.path.join(ROOT, "test", "resources", "iec61937")
DOVI = os.path.join(ROOT, "test", "resources", "dolby-vision")
DOVI_TOOL = os.environ.get("DOVI_TOOL", "dovi_tool")

SIZE = "640x360"
HDR10 = (
    "log-level=error:colorprim=bt2020:transfer=smpte2084:colormatrix=bt2020nc:range=limited:hdr10=1"
    ":master-display=G(13250,34500)B(7500,3000)R(34000,16000)WP(15635,16450)L(10000000,50):max-cll=1000,400"
)
HLG = "log-level=error:colorprim=bt2020:transfer=arib-std-b67:colormatrix=bt2020nc:range=limited"


def ffmpeg(*args):
    subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", *args], check=True)


def picture(pixels, seconds):
    return ["-f", "lavfi", "-i", f"testsrc2=size={SIZE}:rate=24,format={pixels}", "-t", str(seconds)]


def quiet_noise(layout, seconds):
    """Pink noise at -66 dBFS: a faint hiss at most."""
    return ["-f", "lavfi", "-i", f"anoisesrc=color=pink:amplitude=0.0005:sample_rate=48000,aformat=channel_layouts={layout}",
            "-t", str(seconds)]


def hevc(out, pixels, params, seconds=1, dolby_vision=None):
    """HEVC in Matroska; with dolby_vision = (profile, compatibility, enhancement layer) it declares that profile."""
    with tempfile.TemporaryDirectory() as tmp:
        mp4 = os.path.join(tmp, "hevc.mp4")
        ffmpeg(*picture(pixels, seconds), "-c:v", "libx265", "-preset", "ultrafast", "-crf", "32",
               "-x265-params", params, "-tag:v", "hvc1", "-pix_fmt", pixels, mp4)
        if dolby_vision:
            add_dolby_vision(mp4, *dolby_vision)
        # ffmpeg carries the record over as the Matroska block addition mapping, as in real remuxes.
        ffmpeg("-i", mp4, "-c", "copy", out)


def dovi_tool(*args):
    subprocess.run([DOVI_TOOL, *args], check=True, stdout=subprocess.DEVNULL)


def dolby_vision_stream(out, profile, rpu, seconds=1):
    """
    Raw HEVC with an RPU (dovi_tool's [rpu] fixture) in every frame; profile 7
    also with an enhancement layer at half the size, interleaved as on discs.
    """
    frames = 24 * seconds
    with tempfile.TemporaryDirectory() as tmp:
        bl = os.path.join(tmp, "bl.hevc")
        ffmpeg(*picture("yuv420p10le", seconds), "-c:v", "libx265", "-preset", "ultrafast", "-crf", "32",
               "-x265-params", HDR10 + ":repeat-headers=1", "-pix_fmt", "yuv420p10le", bl)
        rpus = os.path.join(tmp, "rpu.bin")
        with open(rpus, "wb") as f:
            f.write(open(os.path.join(DOVI, rpu), "rb").read() * frames)
        if profile == 7:
            el = os.path.join(tmp, "el.hevc")
            ffmpeg("-f", "lavfi", "-i", f"testsrc2=size=320x180:rate=24,format=yuv420p10le", "-t", str(seconds),
                   "-c:v", "libx265", "-preset", "ultrafast", "-crf", "40", "-x265-params", "log-level=error:repeat-headers=1",
                   "-pix_fmt", "yuv420p10le", el)
            el_rpu = os.path.join(tmp, "el-rpu.hevc")
            dovi_tool("inject-rpu", "-i", el, "--rpu-in", rpus, "-o", el_rpu)
            dovi_tool("mux", "--bl", bl, "--el", el_rpu, "-o", out)
        else:
            dovi_tool("inject-rpu", "-i", bl, "--rpu-in", rpus, "-o", out)


def dolby_vision(out, profile, compatibility, rpu):
    """A check sample: [dolby_vision_stream] in Matroska, declaring its profile like a remux."""
    with tempfile.TemporaryDirectory() as tmp:
        stream = os.path.join(tmp, "dv.hevc")
        dolby_vision_stream(stream, profile, rpu)
        mp4 = os.path.join(tmp, "dv.mp4")
        ffmpeg("-framerate", "24", "-f", "hevc", "-i", stream, "-c", "copy", "-tag:v", "hvc1", mp4)
        add_dolby_vision(mp4, profile, compatibility, profile == 7)
        ffmpeg("-i", mp4, "-c", "copy", out)


def boxes(data, start, end):
    pos = start
    while pos < end:
        size, kind = struct.unpack(">I4s", data[pos:pos + 8])
        yield pos, size, kind.decode("latin-1")
        pos += size


def child(data, parent, kind, skip=8):
    pos, size = parent
    return next((p, s) for p, s, k in boxes(data, pos + skip, pos + size) if k == kind)


def add_dolby_vision(mp4, profile, compatibility, enhancement_layer):
    """Appends a dvcC box to the hvc1 sample entry; ffmpeg writes moov last, so no offsets move."""
    data = bytearray(open(mp4, "rb").read())
    top = list(boxes(data, 0, len(data)))
    assert top[-1][2] == "moov", "moov must come last"
    moov = top[-1][:2]
    trak = child(data, moov, "trak")
    mdia = child(data, trak, "mdia")
    minf = child(data, mdia, "minf")
    stbl = child(data, minf, "stbl")
    stsd = child(data, stbl, "stsd")
    hvc1 = child(data, stsd, "hvc1", skip=16)  # stsd: version, flags and entry count first
    # Version 1.0, level 6, RPU and base layer present.
    flags = (profile << 9) | (6 << 3) | 0b100 | (0b010 if enhancement_layer else 0) | 0b001
    record = bytes([1, 0]) + struct.pack(">H", flags) + bytes([compatibility << 4]) + bytes(19)
    box = struct.pack(">I4s", 8 + len(record), b"dvcC") + record
    data[sum(hvc1):sum(hvc1)] = box
    for pos, _ in (moov, trak, mdia, minf, stbl, stsd, hvc1):
        data[pos:pos + 4] = struct.pack(">I", struct.unpack(">I", data[pos:pos + 4])[0] + len(box))
    open(mp4, "wb").write(data)


def audio(out, codec, layout, bitrate, *extra):
    # Five seconds of barely audible noise rather than silence: lossless formats then reach a real
    # bitrate, and a receiver that refuses a bitstream drops the output well within the time.
    ffmpeg(*quiet_noise(layout, 5), "-c:a", codec, "-b:a", bitrate, *extra, out)


class Bits:
    """Big-endian bit fields, as the DTS headers are made of."""

    def __init__(self):
        self.data = bytearray()
        self.pending = 0
        self.count = 0

    def put(self, width, value):
        assert 0 <= value < 1 << width, (width, value)
        self.pending = self.pending << width | value
        self.count += width
        while self.count >= 8:
            self.count -= 8
            self.data.append(self.pending >> self.count & 0xFF)
        self.pending &= (1 << self.count) - 1

    def align(self):
        if self.count:
            self.put(8 - self.count, 0)
        return bytes(self.data)


def with_crc(data, start=0):
    """[data] followed by the CRC-16 (CCITT, initial value 0xFFFF) of what starts at [start]."""
    return data + struct.pack(">H", binascii.crc_hqx(data[start:], 0xFFFF))


def xll_segment(channels, first):
    """One segment of band data: every channel with its own Rice parameter, without prediction."""
    codes = []  # (Rice flag, parameter, zigzag-folded samples)
    for samples in channels:
        folded = [2 * x if x >= 0 else -2 * x - 1 for x in samples]
        if any(folded):
            k = min(range(16), key=lambda k: sum((v >> k) + 1 + k for v in folded))
            codes.append((1, k, folded))
        else:
            codes.append((0, 0, []))  # linear code of width 0: all zero, no sample bits
    bits = Bits()
    if not first:
        bits.put(1, 0)  # new coding parameters
    bits.put(1, 0)  # parameters per channel
    for rice, _, _ in codes:
        bits.put(1, rice)
        if rice:
            bits.put(1, 0)  # no hybrid Rice code
    for _, k, _ in codes:
        if first:
            bits.put(4, k)  # part A: the predictor's warm-up samples, none here
        bits.put(4, k)
    for _, k, folded in codes:
        for v in folded:
            for _ in range(v >> k):
                bits.put(1, 0)
            bits.put(1, 1)
            bits.put(k, v & ((1 << k) - 1))
    return bits.align()


def xll_frame(channels):
    """A lossless frame of 512 samples at 48 kHz, 16 bit, in the order C, L, R, Ls, Rs, LFE."""
    segments = [xll_segment([c[start:start + 256] for c in channels], start == 0) for start in (0, 256)]

    # Channel set sub-header.
    chset = Bits()
    chset_size = 15
    chset.put(10, chset_size - 1)
    chset.put(4, len(channels) - 1)
    chset.put(6, 0b111111)  # no channel is a residual against the core
    chset.put(5, 16 - 1)  # PCM resolution
    chset.put(5, 16 - 1)  # storage unit width
    chset.put(4, 12)  # 48 kHz
    chset.put(2, 0)  # no frequency modifier
    chset.put(2, 0)  # no replacement set
    chset.put(1, 1)  # primary channel set
    chset.put(1, 0)  # no downmix coefficients
    chset.put(1, 1)  # hierarchical
    chset.put(1, 1)  # channel mask follows
    chset.put(16, 0x3F)  # C, L, R, Ls, Rs, LFE1
    chset.put(1, 0)  # no pairwise decorrelation
    for _ in channels:
        chset.put(4, 0)  # no adaptive prediction
    for _ in channels:
        chset.put(2, 0)  # no fixed prediction
    chset = chset.align()
    chset = with_crc(chset + bytes(chset_size - 2 - len(chset)))

    # Navigation table: the size of each segment.
    navi = Bits()
    for segment in segments:
        navi.put(16, len(segment) - 1)
    navi = with_crc(navi.align())

    body = chset + navi + b"".join(segments)
    header_size = 14
    size = (header_size + len(body) + 3) & ~3
    header = Bits()
    header.put(32, 0x41A29547)
    header.put(4, 0)  # version 1
    header.put(8, header_size - 1)
    header.put(5, 16 - 1)  # width of the frame size
    header.put(16, size - 1)
    header.put(4, 0)  # one channel set
    header.put(4, 1)  # two segments
    header.put(4, 8)  # of 256 samples
    header.put(5, 16 - 1)  # width of a segment size
    header.put(2, 0)  # no CRC within the bands
    header.put(1, 0)  # no MSB/LSB split
    header.put(5, 16 - 1)  # width of the channel mask
    header = header.align()
    header = with_crc(header + bytes(header_size - 2 - len(header)), start=4)
    return (header + body).ljust(size, b"\0")


def extension_substream(xll):
    """The extension substream that follows a core frame, with [xll] as its only asset."""
    asset = Bits()
    asset_size = 16
    asset.put(9, asset_size - 1)  # size of this descriptor
    asset.put(3, 0)  # asset index
    asset.put(3, 0)  # no type, language or text
    asset.put(5, 16 - 1)  # PCM resolution
    asset.put(4, 12)  # 48 kHz
    asset.put(8, 6 - 1)  # channels
    asset.put(1, 1)  # channels map to speakers
    asset.put(1, 0)  # no embedded stereo downmix
    asset.put(1, 1)  # speaker mask follows
    asset.put(2, 3)  # of 16 bits
    asset.put(16, 0x000F)  # C, L/R, Ls/Rs, LFE1
    asset.put(3, 0)  # no speaker remapping
    asset.put(2, 0)  # no DRC, no dialogue normalisation
    asset.put(2, 0)  # coding mode: components as listed
    asset.put(12, 0x201)  # the core in front of this substream, and XLL
    asset.put(16, len(xll) - 1)
    asset.put(1, 1)  # XLL sync word present
    asset.put(4, 0)  # no smoothing buffer
    asset.put(5, 8 - 1)  # width of the decoding delay
    asset.put(8, 0)  # no delay
    asset.put(16, 0)  # sync word at the start
    asset.put(3, 0)  # stream ID
    asset = asset.align()
    asset = asset + bytes(asset_size - len(asset))

    header_size = 32
    header = Bits()
    header.put(32, 0x64582025)
    header.put(8, 0)  # user defined
    header.put(2, 0)  # substream index
    header.put(1, 0)  # short header
    header.put(8, header_size - 1)
    header.put(16, header_size + len(xll) - 1)
    header.put(1, 1)  # static fields present
    header.put(2, 2)  # reference clock 48 kHz
    header.put(3, 0)  # 512 samples per frame
    header.put(1, 0)  # no time code
    header.put(3, 0)  # one presentation
    header.put(3, 0)  # one asset
    header.put(1, 1)  # substream active in the presentation
    header.put(8, 1)  # and its asset
    header.put(1, 0)  # no mixing metadata
    header.put(16, len(xll) - 1)  # asset size
    for byte in asset:
        header.put(8, byte)
    header.put(1, 0)  # no backward compatible core within an extension substream
    header = header.align()
    header = with_crc(header + bytes(header_size - 2 - len(header)), start=5)
    return header + xll


def dts_hd(out, core_bitrate):
    """DTS-HD MA 5.1 (see the module's docstring): five seconds of the same noise as the others, at 16 bit."""
    frames = (5 * 48000 + 511) // 512
    with tempfile.TemporaryDirectory() as tmp:
        pcm = os.path.join(tmp, "noise.s16")
        ffmpeg(*quiet_noise("5.1(side)", 6), "-f", "s16le", pcm)
        with open(pcm, "r+b") as f:
            f.truncate(frames * 512 * 6 * 2)
        core = os.path.join(tmp, "core.dts")
        ffmpeg("-f", "s16le", "-ar", "48000", "-channel_layout", "5.1(side)", "-i", pcm,
               "-c:a", "dca", "-b:a", core_bitrate, "-strict", "-2", core)
        data = open(core, "rb").read()
        interleaved = [x for (x,) in struct.iter_unpack("<h", open(pcm, "rb").read())]
        # From FL, FR, FC, LFE, SL, SR to the order of the channel mask.
        channels = [interleaved[i::6] for i in (2, 0, 1, 4, 5, 3)]
        stream = os.path.join(tmp, "noise.dtshd")
        with open(stream, "wb") as f:
            pos = 0
            for frame in range(frames):
                assert data[pos:pos + 4] == b"\x7f\xfe\x80\x01", "core sync word expected"
                size = (struct.unpack(">I", data[pos + 4:pos + 8])[0] >> 4 & 0x3FFF) + 1
                assert size % 4 == 0, "the extension substream must start on 4 bytes"
                extension = extension_substream(xll_frame([c[frame * 512:(frame + 1) * 512] for c in channels]))
                # One HDMI high bitrate burst (IEC 61937 type IV), less its header and DTS-HD start code.
                assert size + len(extension) <= 32768 - 8 - 12
                f.write(data[pos:pos + size] + extension)
                pos += size
        ffmpeg("-i", stream, "-c", "copy", out)


def iec61937(name, codec, bitrate, *spdif):
    """A raw bitstream and the SHA-256 of its IEC 61937 bursts as ffmpeg packs them."""
    out = os.path.join(IEC, name)
    ffmpeg("-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000,aformat=channel_layouts=5.1", "-t", "1",
           "-c:a", codec, "-b:a", bitrate, "-strict", "-2", out)
    with tempfile.TemporaryDirectory() as tmp:
        bursts = os.path.join(tmp, "bursts.spdif")
        ffmpeg("-i", out, "-c", "copy", "-f", "spdif", *spdif, bursts)
        return f"{name} {hashlib.sha256(open(bursts, 'rb').read()).hexdigest()}\n"


os.makedirs(CHECK, exist_ok=True)
os.makedirs(TEST, exist_ok=True)
os.makedirs(IEC, exist_ok=True)

# The playback check, in the order it plays them.
ffmpeg(*picture("yuv420p", 1), "-c:v", "libx264", "-preset", "veryfast", "-crf", "32", "-profile:v", "high", os.path.join(CHECK, "h264.mkv"))
hevc(os.path.join(CHECK, "hevc.mkv"), "yuv420p", "log-level=error")
hevc(os.path.join(CHECK, "hevc-hdr10.mkv"), "yuv420p10le", HDR10)
hevc(os.path.join(CHECK, "hevc-hlg.mkv"), "yuv420p10le", HLG)
dolby_vision(os.path.join(CHECK, "dv-p5.mkv"), 5, 0, "profile5.bin")
dolby_vision(os.path.join(CHECK, "dv-p7.mkv"), 7, 6, "fel_orig.bin")
dolby_vision(os.path.join(CHECK, "dv-p81.mkv"), 8, 1, "mel_to_81.bin")
# SVT-AV1 takes the colours from the frames, not from -color_trc.
ffmpeg(*picture("yuv420p10le,setparams=color_primaries=bt2020:color_trc=smpte2084:colorspace=bt2020nc:range=tv", 1),
       "-c:v", "libsvtav1", "-preset", "12", "-crf", "50", os.path.join(CHECK, "av1-hdr10.mkv"))
ffmpeg(*picture("yuv420p10le", 1), "-c:v", "libvpx-vp9", "-profile:v", "2", "-deadline", "realtime", "-crf", "50", "-b:v", "0",
       os.path.join(CHECK, "vp9-profile2.webm"))
audio(os.path.join(CHECK, "aac.mka"), "aac", "stereo", "64k")
audio(os.path.join(CHECK, "ac3.mka"), "ac3", "5.1", "192k")
audio(os.path.join(CHECK, "eac3.mka"), "eac3", "5.1", "96k")
audio(os.path.join(CHECK, "truehd.mka"), "truehd", "5.1", "0", "-strict", "-2")
audio(os.path.join(CHECK, "dts.mka"), "dca", "5.1", "768k", "-strict", "-2")
dts_hd(os.path.join(CHECK, "dts-hd.mka"), "768k")

# DolbyVisionBaseLayerTest: Main 10 like the real thing, and Main for decoders without Main 10 such as the emulator's.
hevc(os.path.join(TEST, "dv-profile7.mkv"), "yuv420p10le", HDR10, seconds=2, dolby_vision=(7, 6, True))
hevc(os.path.join(TEST, "dv-profile7-8bit.mkv"), "yuv420p", HDR10, seconds=2, dolby_vision=(7, 6, True))

# DolbyVisionSampleTest: a profile 7 stream with enhancement layer and what dovi_tool's mode 2 makes of it.
dolby_vision_stream(os.path.join(DOVI, "profile7_fel.hevc"), 7, "fel_orig.bin")
dovi_tool("-m", "2", "convert", "--discard", "-i", os.path.join(DOVI, "profile7_fel.hevc"), "-o", os.path.join(DOVI, "profile7_fel_to_81.hevc"))

# Iec61937PackerTest: TrueHD in MAT frames, DTS as type IV bursts at the HDMI high bitrate rate.
with open(os.path.join(IEC, "expected.txt"), "w", newline="\n") as expected:
    expected.write(iec61937("truehd.thd", "truehd", "0"))
    expected.write(iec61937("dts.dts", "dca", "768k", "-dtshd_rate", "768000"))

for folder in (CHECK, TEST, IEC, DOVI):
    for name in sorted(os.listdir(folder)):
        print(f"{os.path.getsize(os.path.join(folder, name)):>8}  {os.path.normpath(os.path.join(folder, name))}")
