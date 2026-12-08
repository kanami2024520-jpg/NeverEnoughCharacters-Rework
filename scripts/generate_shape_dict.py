#!/usr/bin/env python3
"""Generate the 小鹤音形 shape table used by the shape-marker search.

Usage:
    python3 scripts/generate_shape_dict.py /path/to/rime-flypy
    python3 scripts/generate_shape_dict.py /path/to/rime-flypy > src/main/resources/assets/nech/shape_dict.txt

The input is the rime-flypy source tree (https://github.com/cubercsl/rime-flypy).
It reads flypydz.dict.yaml and flypy/flypy.primary.dict.yaml and emits:

    char<TAB>shuangpin1,shuangpin2<TAB>shape1,shape2

For a single-character full code like `xlmx` (想), `xl` is the 小鹤双拼 code
and `mx` is the shape code.  One-letter shape prefixes are accepted too.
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

    sp = defaultdict(set)
    shapes = defaultdict(set)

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
            sp[char].add(shuangpin)
            if len(code) >= 3:
                shape = code[2:]
                if 1 <= len(shape) <= 2:
                    # Accept the full shape and its one-letter prefix.
                    shapes[char].add(shape)
                    shapes[char].add(shape[0])

    print("# Generated from rime-flypy (https://github.com/cubercsl/rime-flypy)")
    print("# char<TAB>shuangpin codes<TAB>shape codes (1 and 2 letter forms)")
    for char in sorted(sp, key=lambda c: ord(c)):
        sp_list = ",".join(sorted(sp[char]))
        shape_list = ",".join(sorted(shapes.get(char, ())))
        print(f"{char}\t{sp_list}\t{shape_list}" if shape_list else f"{char}\t{sp_list}\t")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
