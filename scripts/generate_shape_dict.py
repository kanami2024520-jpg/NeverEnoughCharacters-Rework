#!/usr/bin/env python3
"""Generate the 小鹤音形 shape table used by the shape-marker search.

Usage:
    python3 scripts/generate_shape_dict.py /path/to/rime-flypy \
      > src/main/resources/assets/nech/shape_dict.txt

Policy is based on the primary table, not a global short-only rule:

  - if a character has a 3-key short code in primary, only that short shape is
    guaranteed to be encoded;
  - if the 4-key full code is also present in primary, it stays as a valid
    candidate too;
  - if the full code only exists in flypydz (and not primary), it is omitted
    when a short code exists;
  - if there is no short code, the full code is used.

Output format:
    char<TAB>shuangpin<TAB>shape

`shape` is exactly one or two lowercase letters.
"""
from __future__ import annotations

import sys
from collections import defaultdict
from pathlib import Path


def read_yaml_rows(path: Path):
    data = False
    with path.open(encoding="utf-8") as f:
        for raw in f:
            line = raw.strip()
            if not data:
                if line == "...":
                    data = True
                continue
            if not line or line.startswith("#"):
                continue
            parts = line.split()
            if len(parts) >= 2:
                word, code = parts[0], parts[1]
                if len(word) == 1:
                    yield word, code


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__.strip(), file=sys.stderr)
        return 2
    root = Path(sys.argv[1])
    if not (root / "flypydz.dict.yaml").exists():
        print(f"not found: {root / 'flypydz.dict.yaml'}", file=sys.stderr)
        return 1

    # char -> shuangpin -> shapes
    short_primary = defaultdict(lambda: defaultdict(set))
    short_flypydz = defaultdict(lambda: defaultdict(set))
    full_primary = defaultdict(lambda: defaultdict(set))
    full_flypydz = defaultdict(lambda: defaultdict(set))

    sources = [
        (root / "flypydz.dict.yaml", short_flypydz, full_flypydz),
        (root / "flypy" / "flypy.primary.dict.yaml", short_primary, full_primary),
    ]
    for source, short_target, full_target in sources:
        if not source.exists():
            continue
        for char, code in read_yaml_rows(source):
            code = code.strip().lower()
            if len(code) < 2 or not code.isalpha():
                continue
            shuangpin = code[:2]
            if len(shuangpin) != 2:
                continue
            if len(code) == 3:
                short_target[char][shuangpin].add(code[2])
            elif len(code) == 4:
                full_target[char][shuangpin].add(code[2:4])

    print("# Generated from rime-flypy (https://github.com/cubercsl/rime-flypy)")
    print("# char<TAB>shuangpin<TAB>shape")
    print("# short code from primary; full code kept only when it is also in primary")
    all_chars = short_primary.keys() | short_flypydz.keys() | full_primary.keys() | full_flypydz.keys()
    for char in sorted(all_chars, key=lambda c: ord(c)):
        all_sp = (
            short_primary[char].keys()
            | short_flypydz[char].keys()
            | full_primary[char].keys()
            | full_flypydz[char].keys()
        )
        for shuangpin in sorted(all_sp):
            short = short_primary[char].get(shuangpin, set()) | short_flypydz[char].get(shuangpin, set())
            full_in_primary = full_primary[char].get(shuangpin, set())
            full_only_flypydz = full_flypydz[char].get(shuangpin, set())

            if short:
                shapes = set(short)
                # 出简让全/不让全: full code still allowed if primary contains it.
                shapes |= full_in_primary
            else:
                shapes = set(full_in_primary) or set(full_only_flypydz)

            for shape in sorted(shapes):
                if 1 <= len(shape) <= 2:
                    print(f"{char}\t{shuangpin}\t{shape}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
