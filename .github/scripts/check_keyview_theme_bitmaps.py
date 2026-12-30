#!/usr/bin/env python3
"""Pagar CI: setiap pemanggilan KeyView di code keyboard wajib meneruskan
themeIconBitmaps.

Latar (bug v1.0.57, audit 2026-12-30): cabang khusus SPACE dan BACKSPACE
di SboardKeyboardView memanggil KeyView tanpa themeIconBitmaps, sehingga
stiker tema ter-bundle di dua tombol itu (mis. kucing spasi tema Pita)
mustahil tampil dan spasi jatuh ke teks "Sboard". Test lapisan data tidak
menangkapnya karena tidak ada test render Compose. Pagar ini memeriksa
setiap blok pemanggilan KeyView(...) di ui/keyboard: blok harus menyebut
themeIconBitmaps. Definisi fungsi (fun KeyView) dan MiniKeyView pratinjau
(bukan KeyView, memuat bitmap sendiri) tidak kena.

Pemakaian: python3 check_keyview_theme_bitmaps.py [root-repo]
Keluar 1 bila ada pemanggilan tanpa themeIconBitmaps.
"""
import re
import sys
from pathlib import Path


def strip_comments_and_strings(src: str) -> str:
    """Ganti komentar/string/char dengan spasi, posisi & baris dipertahankan,
    supaya kurung di dalamnya tidak mengacaukan pencocokan blok."""
    out = []
    i, n = 0, len(src)
    while i < n:
        c = src[i]
        if src.startswith("//", i):
            j = src.find("\n", i)
            j = n if j == -1 else j
            out.append(" " * (j - i))
            i = j
        elif src.startswith("/*", i):
            j = src.find("*/", i + 2)
            j = n if j == -1 else j + 2
            out.append("".join("\n" if ch == "\n" else " " for ch in src[i:j]))
            i = j
        elif src.startswith('"""', i):
            j = src.find('"""', i + 3)
            j = n if j == -1 else j + 3
            out.append("".join("\n" if ch == "\n" else " " for ch in src[i:j]))
            i = j
        elif c in "\"'":
            j = i + 1
            while j < n:
                if src[j] == "\\":
                    j += 2
                    continue
                if src[j] == c or src[j] == "\n":
                    j += 1
                    break
                j += 1
            out.append(" " * (j - i))
            i = j
        else:
            out.append(c)
            i += 1
    return "".join(out)


def call_block(src: str, open_paren: int) -> str:
    """Isi blok kurung seimbang mulai dari indeks '('."""
    depth = 0
    for i in range(open_paren, len(src)):
        if src[i] == "(":
            depth += 1
        elif src[i] == ")":
            depth -= 1
            if depth == 0:
                return src[open_paren:i + 1]
    return src[open_paren:]


def check_file(path: Path) -> list[str]:
    raw = path.read_text(encoding="utf-8")
    src = strip_comments_and_strings(raw)
    problems = []
    for m in re.finditer(r"\bKeyView\s*\(", src):
        before = src[max(0, m.start() - 12):m.start()]
        if re.search(r"\bfun\s*$", before):
            continue  # definisi fungsi, bukan pemanggilan
        block = call_block(src, src.index("(", m.start()))
        if "themeIconBitmaps" not in block:
            line = src.count("\n", 0, m.start()) + 1
            problems.append(
                f"{path}:{line}: pemanggilan KeyView tanpa themeIconBitmaps "
                "(stiker tema ter-bundle tidak akan tampil di tombol ini)"
            )
    return problems


def main() -> int:
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(".")
    keyboard_dir = root / "app/src/main/java/com/sahalos/sboard/ui/keyboard"
    files = sorted(keyboard_dir.rglob("*.kt"))
    if not files:
        print(f"Tidak ada file Kotlin di {keyboard_dir}", file=sys.stderr)
        return 1
    problems = []
    for f in files:
        problems.extend(check_file(f))
    if problems:
        print("Pagar KeyView/themeIconBitmaps GAGAL:")
        for p in problems:
            print(" -", p)
        return 1
    print(f"Pagar KeyView/themeIconBitmaps OK ({len(files)} file diperiksa).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
