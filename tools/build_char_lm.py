"""
Builds app/src/main/assets/char_lm.bin: a tiny English letter model used to break ties for taps
that land between keys (e.g. after "q" an ambiguous tap between u/i resolves to "u").

Input: plain-text books (we use public-domain Project Gutenberg texts). Only letter statistics are
shipped, never the text itself.

Format: b"PBLM1" + 27*27*26 bytes. Index [p2][p1][c] where p2/p1 are the two previous characters of
the current word (0 = word boundary, 1..26 = a..z) and c is the next letter (0..25). Each byte is
round(-ln(P) * 20), clamped to 255.

Usage: python tools/build_char_lm.py OUT.bin book1.txt [book2.txt ...]
"""
import math
import re
import sys

A = 26
CTX = 27  # boundary + a..z


def strip_gutenberg(text: str) -> str:
    """Drops the Project Gutenberg license header/footer, keeping only the book."""
    start = re.search(r"\*\*\* ?START OF (THE|THIS) PROJECT GUTENBERG.*?\*\*\*", text, re.I | re.S)
    if start:
        text = text[start.end():]
    end = re.search(r"\*\*\* ?END OF (THE|THIS) PROJECT GUTENBERG", text, re.I)
    if end:
        text = text[: end.start()]
    return text


def main() -> None:
    out, books = sys.argv[1], sys.argv[2:]
    uni = [0] * A
    bi = [[0] * A for _ in range(CTX)]
    tri = [[[0] * A for _ in range(CTX)] for _ in range(CTX)]
    words = 0
    for path in books:
        with open(path, encoding="utf-8", errors="ignore") as f:
            text = strip_gutenberg(f.read()).lower()
        for word in re.findall(r"[a-z]+", text):
            words += 1
            p2 = p1 = 0
            for ch in word:
                c = ord(ch) - 97
                uni[c] += 1
                bi[p1][c] += 1
                tri[p2][p1][c] += 1
                p2, p1 = p1, c + 1

    total = sum(uni)
    p_uni = [(u + 1) / (total + A) for u in uni]
    data = bytearray(b"PBLM1")
    for p2 in range(CTX):
        for p1 in range(CTX):
            bi_tot = sum(bi[p1])
            tri_tot = sum(tri[p2][p1])
            for c in range(A):
                p_bi = (bi[p1][c] + 0.5 * A * p_uni[c]) / (bi_tot + 0.5 * A)
                p_tri = (tri[p2][p1][c] + 2 * p_bi) / (tri_tot + 2)
                # Mix so rare contexts still lean on simpler statistics.
                p = 0.7 * p_tri + 0.2 * p_bi + 0.1 * p_uni[c]
                data.append(min(255, round(-math.log(p) * 20)))
    with open(out, "wb") as f:
        f.write(data)
    print(f"{len(books)} books, {words:,} words, {total:,} letters -> {out} ({len(data):,} bytes)")


if __name__ == "__main__":
    main()
