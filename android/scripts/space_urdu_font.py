"""Builds assets/fonts/JameelNooriNastaleeq.ttf, the app's Urdu font.

The font as published (https://urdulabs.com/fonts/jameel-noori-nastaleeq) swaps the space between
Urdu words for a glyph 5 units wide, 0.002 em, so words run into each other on a phone. This gives
that one glyph 320 units, 0.16 em; every letter stays exactly as it was.

Usage:
  python3 android/scripts/space_urdu_font.py "Jameel Noori Nastaleeq Regular.ttf"
"""
import os
import struct
import sys

SPACE_GLYPH = 296
PUBLISHED, WIDER = 5, 320
OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "assets", "fonts", "JameelNooriNastaleeq.ttf")


def checksum(data: bytes) -> int:
    data += b"\0" * (-len(data) % 4)
    return sum(struct.unpack(f">{len(data) // 4}I", data)) & 0xFFFFFFFF


def main(source: str) -> None:
    font = bytearray(open(source, "rb").read())
    tables = {}
    for i in range(struct.unpack_from(">H", font, 4)[0]):
        entry = 12 + 16 * i
        tag, _, offset, length = struct.unpack_from(">4sIII", font, entry)
        tables[tag] = (entry, offset, length)
    entry, offset, length = tables[b"hmtx"]
    width = offset + 4 * SPACE_GLYPH
    assert struct.unpack_from(">H", font, width)[0] == PUBLISHED, "not the published font"
    struct.pack_into(">H", font, width, WIDER)
    struct.pack_into(">I", font, entry + 4, checksum(bytes(font[offset:offset + length])))
    head = tables[b"head"][1]
    struct.pack_into(">I", font, head + 8, 0)
    struct.pack_into(">I", font, head + 8, (0xB1B0AFBA - checksum(bytes(font))) & 0xFFFFFFFF)
    open(OUT, "wb").write(font)
    print(f"{OUT}: the space between words, {PUBLISHED} to {WIDER} units")


if __name__ == "__main__":
    main(sys.argv[1])
