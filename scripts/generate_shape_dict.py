#!/usr/bin/env python3
"""Generate the 小鹤音形 shape table used by the shape-marker search.

Usage:
    python3 scripts/generate_shape_dict.py /path/to/rime-flypy \
      > src/main/resources/assets/nech/shape_dict.txt

Policy: short-code-only (出简不出全).

For each character and each 双拼 code:
  - if a 3-key short code exists, only its 1-letter shape is emitted;
  - otherwise the 4-key full code's 2-letter shape is emitted.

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
    short_shapes = defaultdict(lambda: defaultdict(set))
    full_shapes = defaultdict(lambda: defaultdict(set))

    sources = [root / "flypydz.dict.yaml", root / "flypy" / "flypy.primary.dict.yaml"]
    for source in sources:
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
                short_shapes[char][shuangpin].add(code[2])
            elif len(code) == 4:
                full_shapes[char][shuangpin].add(code[2:4])

    print("# Generated from rime-flypy (https://github.com/cubercsl/rime-flypy)")
    print("# char<TAB>shuangpin<TAB>shape")
    print("# short code wins when present; full code is used only when no short code exists")
    for char in sorted(short_shapes.keys() | full_shapes.keys(), key=lambda c: ord(c)):
        for shuangpin in sorted(short_shapes[char].keys() | full_shapes[char].keys()):
            shapes = short_shapes[char].get(shuangpin)
            if not shapes:
                shapes = full_shapes[char].get(shuangpin, set())
            for shape in sorted(shapes):
                if 1 <= len(shape) <= 2:
                    print(f"{char}\t{shuangpin}\t{shape}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
