"""Rewrite an 8-bit RGB PNG as RGBA, fully opaque, in place (the store asks for a 32-bit icon)."""
import struct
import sys
import zlib


def chunk(kind, body):
    return struct.pack(">I", len(body)) + kind + body + struct.pack(">I", zlib.crc32(kind + body))


path = sys.argv[1]
data = open(path, "rb").read()
pos, packed = 8, b""
while pos < len(data):
    size = struct.unpack(">I", data[pos:pos + 4])[0]
    kind, body = data[pos + 4:pos + 8], data[pos + 8:pos + 8 + size]
    if kind == b"IHDR":
        width, height, depth, colour, _, _, interlace = struct.unpack(">IIBBBBB", body)
    elif kind == b"IDAT":
        packed += body
    pos += 12 + size
if (depth, colour, interlace) == (8, 6, 0):
    sys.exit(0)
if (depth, colour, interlace) != (8, 2, 0):
    sys.exit(f"{path}: expected an 8-bit RGB PNG")

raw, stride = zlib.decompress(packed), width * 3
above, out, pos = bytearray(stride), bytearray(), 0
for _ in range(height):
    kind, line = raw[pos], bytearray(raw[pos + 1:pos + 1 + stride])
    pos += stride + 1
    for i in range(stride):
        a = line[i - 3] if i >= 3 else 0
        b = above[i]
        c = above[i - 3] if i >= 3 else 0
        p = a + b - c
        paeth = a if abs(p - a) <= abs(p - b) and abs(p - a) <= abs(p - c) else b if abs(p - b) <= abs(p - c) else c
        line[i] = (line[i] + (0, a, b, (a + b) // 2, paeth)[kind]) & 255
    above = line
    out.append(0)
    for i in range(0, stride, 3):
        out += line[i:i + 3] + b"\xff"

header = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
with open(path, "wb") as f:
    f.write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header) + chunk(b"IDAT", zlib.compress(bytes(out), 9)) + chunk(b"IEND", b""))
