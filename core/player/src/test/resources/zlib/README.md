# zlib-compressed Matroska tracks

Fixtures for the zlib content compression of Matroska tracks (ContentEncoding > ContentCompression,
ContentCompAlgo 0, as `mkvmerge --compression <tid>:zlib` writes it; GitHub issue 65).

Made by `scripts/media/make-zlib-samples.py fixture`: ffmpeg muxes 2 s of 320x180 MPEG-4 video (track 1, not
compressed), AC-3 stereo audio (track 2) and a PGS subtitle track (track 3) with two events ('Subtitle 1' at
0.2-0.9 s, 'Subtitle 2' at 1.1-1.8 s, plus an empty display set at each end)
into a plain file; the script then rewrites it with one track zlib-compressed (`zlib.compress`, scope 1 = frames).
Frame counts of the uncompressed file: track 1 (mpeg4): 24 frames, track 2 (ac3): 63 frames, track 3 (hdmv_pgs_subtitle): 4 frames.

| File | Compressed track | Frames (blocks) | SHA-256 of the concatenated uncompressed frames |
|---|---|---|---|
| `pgs-zlib.mkv` | 3 (hdmv_pgs_subtitle) | 4 | `e8f84e3f73ba3dbe8bb9c263e21b294b414ca6bdae8ac1458fe2b06d87901134` |
| `audio-zlib.mkv` | 2 (ac3) | 63 | `c9fc31068eb0f1e99b4d6bcd2ed44ae79a0cb02b05096cd72a1db01da749b987` |

The frames are the blocks of the track in file order, as the extractor has to output them after
decompressing (for PGS: all segments of the display sets, for AC-3: the sync frames). The other tracks are
stored uncompressed. SeekHead and Cues are present and point at the rewritten positions.
