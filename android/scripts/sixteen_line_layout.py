#!/usr/bin/env python3
"""Builds assets/quran_16_line.json, the 16 line mushaf's layout without its words.

    python3 android/scripts/build_sixteen_line_quran.py LAYOUT_DB WORDS_DB WBW_TXT words.json
    python3 android/scripts/sixteen_line_layout.py words.json

The apps draw the pages in the DigitalKhatt IndoPak font with the text of
assets/quran_indopak.json, the ayah by ayah reader's own. So a line here only says how many of
that text's words it holds, counted through the Quran, an ayah's end mark being a word too:

  {
    "pages": [                  # 548 pages, in order
      [                         # one page = up to 16 lines
        ["s", 2],               # the banner of surah 2
        ["b"],                  # its bismillah
        ["a", 0, 11],           # 11 words; 1 = a short line, set in the middle
      ],
    ],
    "surahStart": [1, 2, ...],  # first page of each surah (114)
    "juzStart": [1, 2, 20, ...],# first page of each juz (30)
    "quarters": [[1, 2], ...]   # per juz, where its start, rub', nisf and thalatha begin,
  }                             # as [page, line index on the page]

words.json has the same lines word by word, in another edition of the IndoPak text. Both are
matched ayah by ayah on their letters, so every line breaks where it did.
"""
import difflib
import json
import re
import sys
from pathlib import Path

ASSETS = Path(__file__).resolve().parent.parent / "app/src/main/assets"

# Ayah ends that words.json marks with a sajdah ring or a bare sign instead of a numbered ring:
# page index, line, word to surah * 1000 + ayah.
RINGLESS = {
    (64, 14, 2): 3171, (100, 15, 5): 5031, (118, 3, 6): 6036, (145, 8, 4): 7091, (158, 8, 2): 7206,
    (225, 2, 6): 13015, (244, 7, 6): 16050, (263, 7, 2): 17109, (276, 0, 2): 19031, (277, 14, 6): 19058,
    (300, 6, 9): 22018, (306, 10, 1): 22077, (327, 12, 1): 25058, (327, 15, 2): 25060, (337, 10, 5): 26208,
    (340, 8, 11): 27026, (374, 2, 4): 32015, (374, 5, 8): 32018, (383, 6, 1): 33060, (408, 10, 3): 38024,
    (420, 4, 4): 40006, (426, 11, 9): 40069, (431, 15, 8): 41038, (447, 4, 4): 44044, (470, 1, 1): 51054,
    (474, 13, 9): 53062, (534, 7, 4): 84021, (539, 7, 1): 91011, (541, 15, 4): 96019,
}
# Letters that words.json draws with one glyph of its own font.
GLYPHS = {
    "\u075a": "وليتلطف", "\u0767": "ثلثي", "\u0765": "نثٰي", "\u0766": "نثٰي", "\u0768": "لّئي",
    "\u0769": "فّٰي", "\u076a": "كّٰي", "\u0779": "ا", "\u077e": "اٰ",
}
SAME = [("ي\u0654", "ئ"), ("ى\u0654", "ئ"), ("و\u0654", "ؤ"), ("ا\u0654", "أ"), ("ی", "ي"), ("ى", "ي"), ("ک", "ك"), ("ہ", "ه"), ("ھ", "ه"),
        ("ٱ", "ا"), ("\u0670", "")]


def letters(word):
    word = "".join(GLYPHS.get(c, c) for c in word.replace("\u034f", ""))
    for a, b in SAME:
        word = word.replace(a, b)
    return re.sub("[^\u0621-\u063a\u0641-\u064a\u066e-\u06d3\u0750-\u077f]", "", word)


def alike(a, b):
    a, b = letters(a), letters(b)
    return a == b or difflib.SequenceMatcher(None, a, b).ratio() > .6


def ring(word):
    return next((ord(c) - 0xF500 + 1 for c in word if 0xF500 <= ord(c) <= 0xF61D), None)


def main():
    book = json.loads(Path(sys.argv[1]).read_text())
    text = json.loads((ASSETS / "quran_indopak.json").read_text())
    counts = {}
    surah, ayah, pending = 1, 1, []
    for p, page in enumerate(book["pages"]):
        for l, line in enumerate(page):
            if line[0] == "s":
                assert not pending and (line[1] == 1 or ayah > len(text[surah - 1])), line
                surah, ayah = line[1], 1
            elif line[0] == "a":
                counts[p, l] = 0
                for w, word in enumerate(line[2]):
                    pending.append((p, l, word))
                    if ring(word) is None and (p, l, w) not in RINGLESS and "\uf61e" not in word:
                        continue
                    # The ayah is whole: its words, then the ring.
                    assert RINGLESS.get((p, l, w), surah * 1000 + ayah) == surah * 1000 + ayah
                    ours = text[surah - 1][ayah - 1].partition("\u06dd")[0].split(" ")
                    theirs, end = pending[:-1], pending[-1]
                    assert not letters(end[2]), end
                    i = 0
                    for at_page, at_line, old in theirs:
                        # "بعد ما" and "وان لو" are one word there, two here.
                        take = 2 if len(ours) > len(theirs) and i + 1 < len(ours) and letters(ours[i] + ours[i + 1]) == letters(old) else 1
                        assert alike("".join(ours[i:i + take]), old), (surah, ayah, ours[i:i + take], old)
                        counts[at_page, at_line] += take
                        i += take
                    assert i == len(ours), (surah, ayah)
                    counts[end[0], end[1]] += 1
                    ayah, pending = ayah + 1, []
    assert surah == 114 and ayah == 7 and not pending
    assert sum(counts.values()) == sum(len(a.partition("\u06dd")[0].split(" ")) + 1 for s in text for a in s)
    pages = [[["a", line[1], counts[p, l]] if line[0] == "a" else line for l, line in enumerate(page)] for p, page in enumerate(book["pages"])]
    out = ASSETS / "quran_16_line.json"
    out.write_text(json.dumps({"pages": pages, "surahStart": book["surahStart"], "juzStart": book["juzStart"], "quarters": book["quarters"]}, separators=(",", ":")))
    print(f"Wrote {out} ({out.stat().st_size / 1024:.0f} KB)")


if __name__ == "__main__":
    main()
