#!/usr/bin/env python3
"""Compiles every Regex("...") in the app with ICU, the engine Android uses.

The JVM's regex engine (used by unit tests) accepts patterns that Android rejects, such as an
unescaped "}"; on a phone that is a crash. Needs PyICU: pip install PyICU-binary
"""
import glob, re, sys

try:
    import icu
except ImportError:
    sys.exit("PyICU is not installed (pip install PyICU-binary); skipping the Android regex check.")

failed = 0
for path in sorted(glob.glob("app/src/main/java/**/*.kt", recursive=True)):
    for m in re.finditer(r'Regex\("((?:[^"\\]|\\.)*)"', open(path, encoding="utf-8").read()):
        pat = re.sub(r"\\u([0-9A-Fa-f]{4})", lambda x: chr(int(x.group(1), 16)), m.group(1))
        pat = pat.replace("\\\\", "\0").replace('\\"', '"').replace("\\$", "$").replace("\0", "\\")
        try:
            icu.RegexPattern.compile(pat, 0)
        except Exception as e:
            failed += 1
            print(f"{path}: Android cannot compile {m.group(1)!r}: {e.args[0]}")
sys.exit(1 if failed else 0)
