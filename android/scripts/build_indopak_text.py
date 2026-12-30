"""Builds assets/quran_indopak.json, the ayah by ayah reader's Arabic, from QUL's
"Digital Khatt Indopak Script - Ayah by Ayah" (JSON, unzipped):
https://qul.tarteel.ai/resources/quran-script/digital-khatt-indopak-script-ayah-by-ayah

    python3 android/scripts/build_indopak_text.py digital-khatt-indopak-ayah-by-ayah-script.json

The words are kept as given. An ayah's number is left out, since the apps draw it themselves and
the IndoPak count of Al-Fatiha differs from recitation's. The file is a list of surahs, each a list
of ayahs: the words, U+06DD, and any signs that go with the number.
"""
import json
import re
import sys
from pathlib import Path

END = "\u06dd"
source = json.loads(Path(sys.argv[1]).read_text())
surahs = [[] for _ in range(114)]
for key, verse in source.items():
    surah, ayah = map(int, key.split(":"))
    text = verse["text"]
    if key == "1:7":
        # The IndoPak count ends its sixth ayah here: only that number goes, its signs stay.
        text = text.replace("\u202e\u0666", "")
    words, end, signs = text.partition(END)
    signs = re.sub("[\u0660-\u0669]", "", signs)
    words = " ".join(words.split())
    assert end and words and not re.search("[\u0660-\u0669\u202a-\u202e ]", signs) and ayah == len(surahs[surah - 1]) + 1, key
    assert not re.search("[\u0660-\u0669\u202a-\u202e]", words), key
    surahs[surah - 1].append(words + END + signs)
assert sum(map(len, surahs)) == 6236
out = Path(__file__).parent.parent / "app/src/main/assets/quran_indopak.json"
out.write_text(json.dumps(surahs, ensure_ascii=False, separators=(",", ":")))
print(out, out.stat().st_size)
