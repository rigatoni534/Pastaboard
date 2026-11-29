"""
Builds app/src/main/assets/dict_en.tsv from AOSP LatinIME's English word list
(platform/packages/inputmethods/LatinIME, dictionaries/en_US_wordlist.combined.gz, Apache 2.0).

Output (UTF-8, one entry per line):
    word<TAB>frequency[<TAB>o]     o = possibly offensive (never suggested, only accepted if typed)
    >typo<TAB>correction            "always fix" shortcuts, e.g. >dont<TAB>don't

Usage: python tools/build_dictionary.py en_US_wordlist.combined OUT.tsv
"""
import re
import sys

src, out = sys.argv[1], sys.argv[2]
words, shortcuts = [], []
current = None
with open(src, encoding="utf-8") as f:
    for line in f:
        if line.startswith(" word="):
            fields = dict(kv.split("=", 1) for kv in line.strip().split(","))
            current = fields
            if fields.get("not_a_word") == "true":
                continue
            word = fields["word"]
            if not re.fullmatch(r"[A-Za-z][A-Za-z']*", word):
                continue  # skip numbers, emails, punctuation-only entries
            freq = int(fields.get("f", "0"))
            flag = "\to" if fields.get("possibly_offensive") == "true" else ""
            words.append(f"{word}\t{freq}{flag}")
        elif line.startswith("  shortcut=") and current is not None and current.get("not_a_word") == "true":
            target = line.strip().split(",")[0].split("=", 1)[1]
            shortcuts.append(f">{current['word']}\t{target}")

with open(out, "w", encoding="utf-8", newline="\n") as f:
    f.write("\n".join(words + shortcuts) + "\n")
print(f"{len(words):,} words, {len(shortcuts)} shortcuts -> {out}")
