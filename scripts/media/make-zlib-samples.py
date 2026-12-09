#!/usr/bin/env python3
"""
Makes Matroska files with zlib-compressed tracks (ContentEncoding > ContentCompression, ContentCompAlgo 0),
as older mkvmerge versions write them with `--compression <tid>:zlib`, typically for PGS subtitles. Media3's
MatroskaExtractor used to reject such files (GitHub issue 65). mkvmerge itself is not needed: this script
writes the PGS stream and rewrites the Matroska container on its own. Needs Python 3 with Pillow, ffmpeg
(with libx265 for the issue sample) and ffprobe on the PATH.

Subcommands:

  pgs OUT.sup --size 1920x1080 --event START END TEXT [--event ...]
      A PGS (HDMV presentation graphics) stream: one display set per event (PCS, WDS, PDS, ODS, END) and an
      empty display set at each end time. The text is white with a black outline; "\\n" starts a new line.

  compress IN.mkv OUT.mkv --track N
      Rewrites IN.mkv with track number N zlib-compressed like mkvmerge does it: the TrackEntry gets
      ContentEncodings > ContentEncoding (order 0, scope 1 = frames, type 0 = compression, algo 0 = zlib),
      every frame of the track in SimpleBlock/Block elements is compressed with zlib.compress (a standard zlib
      stream with header). Laced blocks (Xiph, EBML, fixed) of that track are decoded and written again as
      Xiph lacing. All sizes are recomputed; SeekHead (rewritten, first in the segment) and Cues (rewritten,
      last) point at the new positions. Limitations: CueRelativePosition, Cluster Position and PrevSize are
      dropped (all optional), Void elements are dropped, segments and clusters need known sizes.
      The result is checked with ffmpeg: it must decode without errors and its packets (as ffmpeg demuxes,
      i.e. decompressed) must be identical to those of the input.

  fixture
      The unit test fixtures in core/player/src/test/resources/zlib (pgs-zlib.mkv, audio-zlib.mkv) and their
      README.md with track numbers, frame counts and SHA-256 of the uncompressed frames of the compressed track.

  issue65 --out DIR
      The emulator samples resembling the file of the issue (60 s, 1080p HEVC Main10 HDR10, AC-3 5.1, PGS with
      10 events): issue65-plain.mkv, issue65-pgs-zlib.mkv, issue65-audio-zlib.mkv and ffmpeg-subtitle-check.png
      (DIR is created if missing).

    python3 scripts/media/make-zlib-samples.py fixture
    python3 scripts/media/make-zlib-samples.py issue65 --out ./issue65-samples
"""
import argparse
import hashlib
import itertools
import json
import os
import struct
import subprocess
import tempfile
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "..")
FIXTURES = os.path.normpath(os.path.join(ROOT, "core", "player", "src", "test", "resources", "zlib"))
FONTS = [r"C:\Windows\Fonts\arialbd.ttf", r"C:\Windows\Fonts\arial.ttf",
         "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf", "/Library/Fonts/Arial Bold.ttf"]
HDR10 = (
    "log-level=error:colorprim=bt2020:transfer=smpte2084:colormatrix=bt2020nc:range=limited:hdr10=1"
    ":master-display=G(13250,34500)B(7500,3000)R(34000,16000)WP(15635,16450)L(10000000,50):max-cll=1000,400"
    ":keyint=48"
)


def ffmpeg(*args, capture=False):
    result = subprocess.run(["ffmpeg", "-hide_banner", "-loglevel", "error", "-y", *args],
                            check=True, capture_output=capture, text=capture)
    return result.stdout if capture else None


# ---------------------------------------------------------------------------------------------------------
# PGS
# ---------------------------------------------------------------------------------------------------------

def segment(kind, pts, data):
    return b"PG" + struct.pack(">IIBH", pts & 0xFFFFFFFF, 0, kind, len(data)) + data


def rle_line(row):
    out = bytearray()
    for color, group in itertools.groupby(row):
        n = len(list(group))
        while n > 0:
            run = min(n, 16383)
            n -= run
            if color == 0:
                out += bytes([0, run]) if run < 64 else bytes([0, 0x40 | run >> 8, run & 0xFF])
            elif run == 1:
                out.append(color)
            elif run == 2:
                out += bytes([color, color])
            elif run < 64:
                out += bytes([0, 0x80 | run, color])
            else:
                out += bytes([0, 0xC0 | run >> 8, run & 0xFF, color])
    out += b"\0\0"
    return bytes(out)


def rle(pixels, width, height):
    return b"".join(rle_line(pixels[y * width:(y + 1) * width]) for y in range(height))


def ycrcb(r, g, b):
    """BT.709, limited range, as the players decode PGS palettes of HD streams."""
    y = 16 + 0.1826 * r + 0.6142 * g + 0.0620 * b
    cb = 128 - 0.1006 * r - 0.3386 * g + 0.4392 * b
    cr = 128 + 0.4392 * r - 0.3989 * g - 0.0403 * b
    return [max(0, min(255, round(v))) for v in (y, cr, cb)]


def load_font(size):
    from PIL import ImageFont
    for path in FONTS:
        if os.path.exists(path):
            return ImageFont.truetype(path, size)
    raise SystemExit("No TrueType font found, add one to FONTS")


def render(text, height):
    """Returns (width, height, palette [(r, g, b, a)], pixel indexes) of the text, index 0 transparent."""
    from PIL import Image, ImageDraw
    size = max(14, height // 16)
    outline = max(2, size // 12)
    font = load_font(size)
    pad = outline + 2
    probe = ImageDraw.Draw(Image.new("RGBA", (1, 1)))
    left, top, right, bottom = probe.multiline_textbbox((0, 0), text, font=font, stroke_width=outline, align="center")
    w, h = right - left + 2 * pad, bottom - top + 2 * pad
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    ImageDraw.Draw(img).multiline_text((pad - left, pad - top), text, font=font, fill=(255, 255, 255, 255),
                                       stroke_width=outline, stroke_fill=(0, 0, 0, 255), align="center")
    pix = img.load()
    for yy in range(h):
        for xx in range(w):
            if pix[xx, yy][3] < 8:
                pix[xx, yy] = (0, 0, 0, 0)
    q = img.quantize(colors=32, method=Image.Quantize.FASTOCTREE, dither=Image.Dither.NONE)
    flat = q.getpalette("RGBA")
    used = sorted(index for _, index in q.getcolors())
    palette = [tuple(flat[i * 4:i * 4 + 4]) for i in used]
    transparent = min(range(len(used)), key=lambda i: palette[i][3])
    order = [transparent] + [i for i in range(len(used)) if i != transparent]
    lut = [0] * 256
    for new, i in enumerate(order):
        lut[used[i]] = new
    pixels = bytes(q.point(lut).tobytes())
    return w, h, [palette[i] for i in order], pixels


def pcs(pts, number, width, height, state, objects):
    data = struct.pack(">HHBHBBBB", width, height, 0x10, number, state, 0, 0, len(objects))
    for x, y in objects:
        data += struct.pack(">HBBHH", 0, 0, 0, x, y)
    return segment(0x16, pts, data)


def wds(pts, x, y, w, h):
    return segment(0x17, pts, struct.pack(">BBHHHH", 1, 0, x, y, w, h))


def ods(pts, w, h, rle_data):
    out = b""
    first = True
    pos = 0
    while first or pos < len(rle_data):
        room = 65535 - (11 if first else 4)
        chunk = rle_data[pos:pos + room]
        pos += len(chunk)
        last = pos >= len(rle_data)
        flag = (0x80 if first else 0) | (0x40 if last else 0)
        data = struct.pack(">HBB", 0, 0, flag)
        if first:
            data += struct.pack(">I", len(rle_data) + 4)[1:] + struct.pack(">HH", w, h)
        out += segment(0x15, pts, data + chunk)
        first = False
    return out


def make_pgs(events, width, height):
    """events: [(start seconds, end seconds, text)] -> .sup bytes."""
    out = b""
    number = 0
    for start, end, text in events:
        w, h, palette, pixels = render(text.replace("\\n", "\n"), height)
        x, y = (width - w) // 2, height - h - height // 12
        pts = round(start * 90000)
        pds = struct.pack(">BB", 0, 0)
        for i, (r, g, b, a) in enumerate(palette):
            pds += bytes([i, *ycrcb(r, g, b), a])
        out += pcs(pts, number, width, height, 0x80, [(x, y)]) + wds(pts, x, y, w, h)
        out += segment(0x14, pts, pds) + ods(pts, w, h, rle(pixels, w, h)) + segment(0x80, pts, b"")
        end_pts = round(end * 90000)
        out += pcs(end_pts, number + 1, width, height, 0x00, []) + wds(end_pts, x, y, w, h) + segment(0x80, end_pts, b"")
        number += 2
    return out


# ---------------------------------------------------------------------------------------------------------
# EBML / Matroska
# ---------------------------------------------------------------------------------------------------------

SEGMENT, SEEKHEAD, INFO, TRACKS, CLUSTER, CUES = 0x18538067, 0x114D9B74, 0x1549A966, 0x1654AE6B, 0x1F43B675, 0x1C53BB6B
VOID, TRACK_ENTRY, TRACK_NUMBER = 0xEC, 0xAE, 0xD7
BLOCK_GROUP, BLOCK, SIMPLE_BLOCK = 0xA0, 0xA1, 0xA3
CUE_POINT, CUE_TRACK_POSITIONS, CUE_CLUSTER_POSITION, CUE_RELATIVE_POSITION = 0xBB, 0xB7, 0xF1, 0xF0
CLUSTER_POSITION, CLUSTER_PREV_SIZE = 0xA7, 0xAB
SEEK, SEEK_ID, SEEK_POSITION = 0x4DBB, 0x53AB, 0x53AC
CONTENT_ENCODINGS, CONTENT_ENCODING, CONTENT_COMPRESSION, CONTENT_COMP_ALGO = 0x6D80, 0x6240, 0x5034, 0x4254
ENCODING_ORDER, ENCODING_SCOPE, ENCODING_TYPE = 0x5031, 0x5032, 0x5033


def read_id(buf, pos):
    n = 9 - buf[pos].bit_length()
    return int.from_bytes(buf[pos:pos + n], "big"), pos + n


def read_vint(buf, pos):
    """(value with the marker bit removed, length, all value bits set = unknown)."""
    n = 9 - buf[pos].bit_length()
    value = buf[pos] & (0xFF >> n)
    for b in buf[pos + 1:pos + n]:
        value = value << 8 | b
    return value, n, value == (1 << 7 * n) - 1


def read_size(buf, pos):
    value, n, unknown = read_vint(buf, pos)
    return (None if unknown else value), pos + n


def parse(buf, start, end):
    """Children of a master element as (id, header start, data start, data end)."""
    pos = start
    while pos < end:
        header = pos
        eid, pos = read_id(buf, pos)
        size, pos = read_size(buf, pos)
        if size is None:
            if eid != SEGMENT:
                raise SystemExit(f"Element 0x{eid:X} with unknown size is not supported")
            size = end - pos
        yield eid, header, pos, pos + size
        pos += size


def enc_id(eid):
    return eid.to_bytes((eid.bit_length() + 7) // 8, "big")


def enc_size(n, length=None):
    length = length or next(l for l in range(1, 9) if n < (1 << 7 * l) - 1)
    return (n | 1 << 7 * length).to_bytes(length, "big")


def elem(eid, payload):
    return enc_id(eid) + enc_size(len(payload)) + payload


def uint(eid, value):
    return elem(eid, value.to_bytes(max(1, (value.bit_length() + 7) // 8), "big"))


def lace_sizes(data, lacing):
    """Splits the payload after the block header into frames."""
    if lacing == 0:
        return [data]
    count, pos = data[0] + 1, 1
    sizes = []
    if lacing == 1:  # Xiph
        for _ in range(count - 1):
            size = 0
            while data[pos] == 255:
                size += 255
                pos += 1
            size += data[pos]
            pos += 1
            sizes.append(size)
    elif lacing == 3:  # EBML
        value, n, _ = read_vint(data, pos)
        pos += n
        sizes.append(value)
        for _ in range(count - 2):
            value, n, _ = read_vint(data, pos)
            pos += n
            sizes.append(sizes[-1] + value - ((1 << 7 * n - 1) - 1))
    else:  # fixed
        each = (len(data) - 1) // count
        sizes = [each] * (count - 1)
    frames = []
    for size in sizes:
        frames.append(data[pos:pos + size])
        pos += size
    frames.append(data[pos:])
    return frames


def split_block(payload):
    """(track number, header bytes after the track number (timecode, flags), frames)."""
    track, n, _ = read_vint(payload, 0)
    flags = payload[n + 2]
    return track, n, payload[n:n + 3], lace_sizes(payload[n + 3:], (flags >> 1) & 3)


def rewrite_block(payload, target):
    track, n, rest, frames = split_block(payload)
    if track != target:
        return payload
    frames = [zlib.compress(f) for f in frames]
    flags = rest[2] & ~0x06
    if len(frames) > 1:  # sizes differ now, so fixed lacing is out; Xiph works for any sizes
        flags |= 0x02
        lacing = bytes([len(frames) - 1])
        for f in frames[:-1]:
            lacing += b"\xff" * (len(f) // 255) + bytes([len(f) % 255])
        return payload[:n] + rest[:2] + bytes([flags]) + lacing + b"".join(frames)
    return payload[:n] + rest[:2] + bytes([flags]) + frames[0]


def rewrite_cluster(buf, start, end, target):
    out = b""
    for eid, h, ds, de in parse(buf, start, end):
        if eid in (CLUSTER_POSITION, CLUSTER_PREV_SIZE):
            continue
        if eid == SIMPLE_BLOCK:
            out += elem(eid, rewrite_block(buf[ds:de], target))
        elif eid == BLOCK_GROUP:
            group = b""
            for geid, gh, gds, gde in parse(buf, ds, de):
                group += elem(geid, rewrite_block(buf[gds:gde], target)) if geid == BLOCK else buf[gh:gde]
            out += elem(eid, group)
        else:
            out += buf[h:de]
    return out


def rewrite_tracks(buf, start, end, target):
    out = b""
    found = False
    for eid, h, ds, de in parse(buf, start, end):
        if eid != TRACK_ENTRY:
            out += buf[h:de]
            continue
        children = list(parse(buf, ds, de))
        number = next(int.from_bytes(buf[cds:cde], "big") for ceid, _, cds, cde in children if ceid == TRACK_NUMBER)
        entry = buf[ds:de]
        if number == target:
            if any(ceid == CONTENT_ENCODINGS for ceid, *_ in children):
                raise SystemExit(f"Track {target} already has ContentEncodings")
            found = True
            compression = elem(CONTENT_COMPRESSION, uint(CONTENT_COMP_ALGO, 0))
            entry += elem(CONTENT_ENCODINGS, elem(CONTENT_ENCODING, uint(ENCODING_ORDER, 0) + uint(ENCODING_SCOPE, 1)
                                                  + uint(ENCODING_TYPE, 0) + compression))
        out += elem(TRACK_ENTRY, entry)
    if not found:
        raise SystemExit(f"Track {target} not found")
    return out


def rewrite_cues(buf, start, end, cluster_map):
    out = b""
    for eid, h, ds, de in parse(buf, start, end):
        if eid != CUE_POINT:
            out += buf[h:de]
            continue
        point = b""
        for peid, ph, pds, pde in parse(buf, ds, de):
            if peid != CUE_TRACK_POSITIONS:
                point += buf[ph:pde]
                continue
            positions = b""
            for teid, th, tds, tde in parse(buf, pds, pde):
                if teid == CUE_RELATIVE_POSITION:
                    continue
                if teid == CUE_CLUSTER_POSITION:
                    positions += elem(teid, cluster_map[int.from_bytes(buf[tds:tde], "big")].to_bytes(8, "big"))
                else:
                    positions += buf[th:tde]
            point += elem(peid, positions)
        out += elem(eid, point)
    return out


def seek_head(entries):
    """entries: [(element id, position in the segment)]; fixed 8 byte positions keep the size independent of them."""
    return elem(SEEKHEAD, b"".join(elem(SEEK, elem(SEEK_ID, enc_id(i)) + elem(SEEK_POSITION, p.to_bytes(8, "big")))
                                   for i, p in entries))


def compress_track(src, dst, target):
    buf = open(src, "rb").read()
    top = list(parse(buf, 0, len(buf)))
    header = buf[top[0][1]:top[0][3]]
    seg = next(t for t in top if t[0] == SEGMENT)
    items = []  # (id, bytes, old position in the segment or None)
    cues = None
    for eid, h, ds, de in parse(buf, seg[2], seg[3]):
        if eid in (VOID, SEEKHEAD):
            continue
        if eid == CUES:
            cues = (ds, de)
        elif eid == CLUSTER:
            items.append((eid, elem(eid, rewrite_cluster(buf, ds, de, target)), h - seg[2]))
        elif eid == TRACKS:
            items.append((eid, elem(eid, rewrite_tracks(buf, ds, de, target)), None))
        else:
            items.append((eid, buf[h:de], None))
    seekable = [i for i, _, _ in items if i != CLUSTER] + ([CUES] if cues else [])
    size = len(seek_head([(i, 0) for i in seekable]))
    pos, entries, cluster_map = size, [], {}
    for eid, data, old in items:
        if eid == CLUSTER:
            cluster_map[old] = pos
        else:
            entries.append((eid, pos))
        pos += len(data)
    body = b"".join(d for _, d, _ in items)
    if cues:
        entries.append((CUES, pos))
        body += elem(CUES, rewrite_cues(buf, *cues, cluster_map))
    head = seek_head(entries)
    assert len(head) == size
    payload = head + body
    with open(dst, "wb") as f:
        f.write(header + enc_id(SEGMENT) + enc_size(len(payload), 8) + payload)


def track_frames(path, track):
    """The frames of a track in file order, uncompressed by this reader (zlib per ContentCompAlgo 0)."""
    buf = open(path, "rb").read()
    seg = next(t for t in parse(buf, 0, len(buf)) if t[0] == SEGMENT)
    zipped = False
    frames = []
    for eid, h, ds, de in parse(buf, seg[2], seg[3]):
        if eid == TRACKS:
            for teid, th, tds, tde in parse(buf, ds, de):
                children = list(parse(buf, tds, tde))
                if any(c[0] == TRACK_NUMBER and int.from_bytes(buf[c[2]:c[3]], "big") == track for c in children):
                    zipped = any(c[0] == CONTENT_ENCODINGS for c in children)
        elif eid == CLUSTER:
            for ceid, ch, cds, cde in parse(buf, ds, de):
                blocks = []
                if ceid == SIMPLE_BLOCK:
                    blocks.append(buf[cds:cde])
                elif ceid == BLOCK_GROUP:
                    blocks += [buf[g[2]:g[3]] for g in parse(buf, cds, cde) if g[0] == BLOCK]
                for payload in blocks:
                    number, _, _, fs = split_block(payload)
                    if number == track:
                        frames += [zlib.decompress(f) if zipped else f for f in fs]
    return frames


def track_numbers(path):
    """{track number: codec type} via ffprobe (ffmpeg numbers the tracks in stream order from 1)."""
    out = subprocess.run(["ffprobe", "-v", "error", "-show_streams", "-of", "json", path],
                         check=True, capture_output=True, text=True).stdout
    return {s["index"] + 1: s["codec_name"] for s in json.loads(out)["streams"]}


def packets(path):
    return ffmpeg("-i", path, "-map", "0", "-c", "copy", "-f", "framemd5", "-", capture=True)


def verify(original, rewritten, track):
    """ffprobe and decode the rewritten file and compare the packets ffmpeg demuxes with the original's."""
    a, b = track_numbers(original), track_numbers(rewritten)
    assert a == b, f"streams differ: {a} vs {b}"
    errors = subprocess.run(["ffmpeg", "-v", "error", "-i", rewritten, "-map", "0", "-c:s", "dvdsub", "-f", "null", "-"],
                            capture_output=True, text=True).stderr
    assert not errors.strip(), f"decode errors: {errors}"
    same = packets(original) == packets(rewritten)
    assert same, "packets differ"
    mine = track_frames(original, track) == track_frames(rewritten, track)
    assert mine, "frames of the track differ (own reader)"
    print(f"verified {os.path.basename(rewritten)}: streams {b}, decodes cleanly, packets identical (ffmpeg framemd5 and own reader)")


# ---------------------------------------------------------------------------------------------------------
# Builders
# ---------------------------------------------------------------------------------------------------------

def sup_file(path, events, size):
    width, height = map(int, size.split("x"))
    with open(path, "wb") as f:
        f.write(make_pgs(events, width, height))


def check_sup(sup, tmp):
    """Muxes the .sup into Matroska and lets ffmpeg decode it."""
    mkv = os.path.join(tmp, "sup-check.mkv")
    ffmpeg("-i", sup, "-c:s", "copy", mkv)
    errors = subprocess.run(["ffmpeg", "-v", "error", "-i", mkv, "-map", "0:s", "-c:s", "dvdsub", "-f", "null", "-"],
                            capture_output=True, text=True).stderr
    assert not errors.strip(), f"PGS decode errors: {errors}"
    codec = subprocess.run(["ffprobe", "-v", "error", "-select_streams", "s", "-show_entries", "stream=codec_name",
                            "-of", "csv=p=0", mkv], capture_output=True, text=True).stdout.strip()
    assert codec == "hdmv_pgs_subtitle", codec


def sha(frames):
    return hashlib.sha256(b"".join(frames)).hexdigest()


def fixture():
    events = [(0.2, 0.9, "Subtitle 1"), (1.1, 1.8, "Subtitle 2")]
    os.makedirs(FIXTURES, exist_ok=True)
    with tempfile.TemporaryDirectory() as tmp:
        sup = os.path.join(tmp, "s.sup")
        sup_file(sup, events, "320x180")
        check_sup(sup, tmp)
        plain = os.path.join(tmp, "plain.mkv")
        ffmpeg("-f", "lavfi", "-i", "testsrc2=size=320x180:rate=12", "-f", "lavfi", "-i", "sine=frequency=440:sample_rate=48000",
               "-i", sup, "-map", "0:v", "-map", "1:a", "-map", "2:s", "-t", "2", "-c:v", "mpeg4", "-q:v", "10", "-g", "12",
               "-c:a", "ac3", "-b:a", "64k", "-ac", "2", "-c:s", "copy", plain)
        tracks = track_numbers(plain)
        print("tracks", tracks)
        lines = []
        for name, track in (("pgs-zlib.mkv", 3), ("audio-zlib.mkv", 2)):
            out = os.path.join(FIXTURES, name)
            compress_track(plain, out, track)
            verify(plain, out, track)
            frames = track_frames(plain, track)
            lines.append(f"| `{name}` | {track} ({tracks[track]}) | {len(frames)} | `{sha(frames)}` |")
        counts = ", ".join(f"track {t} ({c}): {len(track_frames(plain, t))} frames" for t, c in tracks.items())
    readme = f"""# zlib-compressed Matroska tracks

Fixtures for the zlib content compression of Matroska tracks (ContentEncoding > ContentCompression,
ContentCompAlgo 0, as `mkvmerge --compression <tid>:zlib` writes it; GitHub issue 65).

Made by `scripts/media/make-zlib-samples.py fixture`: ffmpeg muxes 2 s of 320x180 MPEG-4 video (track 1, not
compressed), AC-3 stereo audio (track 2) and a PGS subtitle track (track 3) with two events ({events[0][2]!r} at
{events[0][0]}-{events[0][1]} s, {events[1][2]!r} at {events[1][0]}-{events[1][1]} s, plus an empty display set at each end)
into a plain file; the script then rewrites it with one track zlib-compressed (`zlib.compress`, scope 1 = frames).
Frame counts of the uncompressed file: {counts}.

| File | Compressed track | Frames (blocks) | SHA-256 of the concatenated uncompressed frames |
|---|---|---|---|
""" + "\n".join(lines) + """

The frames are the blocks of the track in file order, as the extractor has to output them after
decompressing (for PGS: all segments of the display sets, for AC-3: the sync frames). The other tracks are
stored uncompressed. SeekHead and Cues are present and point at the rewritten positions.
"""
    with open(os.path.join(FIXTURES, "README.md"), "w", newline="\n") as f:
        f.write(readme)
    for name in sorted(os.listdir(FIXTURES)):
        print(f"{os.path.getsize(os.path.join(FIXTURES, name)):>8}  {os.path.join(FIXTURES, name)}")


def issue65(out):
    os.makedirs(out, exist_ok=True)
    events = [(5 * i, 5 * i + 3, f"Subtitle {i} at 00:{5 * i:02d}") for i in range(1, 11)]
    plain = os.path.join(out, "issue65-plain.mkv")
    font = "C\\:/Windows/Fonts/arial.ttf"
    picture = (f"testsrc2=size=1920x1080:rate=24,drawtext=fontfile='{font}':text='%{{pts\\:hms}}':x=(w-tw)/2:y=80:"
               "fontsize=110:fontcolor=white:box=1:boxcolor=black@0.6:boxborderw=12,format=yuv420p10le")
    with tempfile.TemporaryDirectory() as tmp:
        sup = os.path.join(tmp, "s.sup")
        sup_file(sup, events, "1920x1080")
        check_sup(sup, tmp)
        ffmpeg("-f", "lavfi", "-i", picture, "-f", "lavfi",
               "-i", "sine=frequency=440:sample_rate=48000,aformat=channel_layouts=5.1", "-i", sup,
               "-map", "0:v", "-map", "1:a", "-map", "2:s", "-t", "60",
               "-c:v", "libx265", "-preset", "ultrafast", "-crf", "28", "-pix_fmt", "yuv420p10le", "-x265-params", HDR10,
               "-c:a", "ac3", "-b:a", "448k", "-c:s", "copy",
               "-metadata:s:a:0", "language=eng", "-metadata:s:s:0", "language=eng",
               "-disposition:s:0", "default", plain)
    print("tracks", track_numbers(plain))
    for name, track in (("issue65-pgs-zlib.mkv", 3), ("issue65-audio-zlib.mkv", 2)):
        path = os.path.join(out, name)
        compress_track(plain, path, track)
        verify(plain, path, track)
    check_png(os.path.join(out, "issue65-pgs-zlib.mkv"), os.path.join(out, "ffmpeg-subtitle-check.png"))
    for name in sorted(os.listdir(out)):
        print(f"{os.path.getsize(os.path.join(out, name)):>10}  {os.path.join(out, name)}")


def check_png(mkv, png):
    """One frame at 6 s (event 1 shows 5-8 s) with the subtitle overlaid."""
    ffmpeg("-i", mkv, "-filter_complex", "[0:v][0:s]overlay[o]", "-map", "[o]", "-ss", "6", "-frames:v", "1", png)


def main():
    p = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    sub = p.add_subparsers(dest="cmd", required=True)
    s = sub.add_parser("pgs")
    s.add_argument("out")
    s.add_argument("--size", default="1920x1080")
    s.add_argument("--event", nargs=3, action="append", metavar=("START", "END", "TEXT"), required=True)
    s = sub.add_parser("compress")
    s.add_argument("src")
    s.add_argument("dst")
    s.add_argument("--track", type=int, required=True)
    sub.add_parser("fixture")
    s = sub.add_parser("issue65")
    s.add_argument("--out", required=True)
    a = p.parse_args()
    if a.cmd == "pgs":
        sup_file(a.out, [(float(x), float(y), t) for x, y, t in a.event], a.size)
        with tempfile.TemporaryDirectory() as tmp:
            check_sup(a.out, tmp)
    elif a.cmd == "compress":
        compress_track(a.src, a.dst, a.track)
        verify(a.src, a.dst, a.track)
    elif a.cmd == "fixture":
        fixture()
    else:
        issue65(a.out)


if __name__ == "__main__":
    main()
