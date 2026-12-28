#!/usr/bin/env python3
"""Copy the app's Kotlin sources for detekt, with `Type.serializer()` written as `serializer<Type>()`.

detekt analyses code without Kotlin compiler plugins, so it cannot see the `serializer()` function
that the kotlinx.serialization plugin adds to every @Serializable class. Each such call was a
compiler error in detekt's analysis, and every value derived from it lost its type (151 errors on
Dec 28), which silently switched off the type-based rules on those lines.

`kotlinx.serialization.serializer<Type>()` is the library's own lookup of the same serializer, with
the same type (KSerializer<Type>), and it resolves without the plugin. The rewrite stays on the same
line, so every finding keeps its file and line. The app's sources are never changed: the copy goes
under app/build/detekt/shim, and detekt runs with that folder as its base path, so report and
baseline paths read exactly as the real ones (docs/design/static-analysis.md).

    serializer_shim.py <source dir> <out dir>    # prints how many calls it rewrote
"""
from __future__ import annotations

import re
import shutil
import sys
from pathlib import Path

# A type name, optionally qualified (com.example.Foo, Outer.Inner), then `.serializer()` with no
# arguments, not preceded by a word character or a dot. Lower-case parts are read as a package. A call
# the pattern gets wrong becomes a compiler error in the analysis and fails the check (the safe side),
# and so does one it misses, such as
# `Foo.serializer(arg)` for a generic class.
CALL = re.compile(r"(?<![\w.])((?:[a-z_][\w]*\.)*(?:[A-Z][\w]*\.)*[A-Z][\w]*)\.serializer\(\)")
# A bare `serializer()` inside a @Serializable class or its companion calls the plugin's companion
# function. The library's `serializer<T>()` infers the same T from where the value goes (for example
# `encodeToString(serializer(), this)`), so only the package is added.
BARE = re.compile(r"(?<![\w.>])serializer\(\)")


def rewrite(text: str) -> tuple[str, int]:
    text, typed = CALL.subn(lambda m: f"kotlinx.serialization.serializer<{m.group(1)}>()", text)
    text, bare = BARE.subn("kotlinx.serialization.serializer()", text)
    return text, typed + bare


def main(argv: list[str]) -> int:
    if len(argv) != 2:
        print(__doc__.strip().splitlines()[-1].strip(), file=sys.stderr)
        return 2
    src, out = Path(argv[0]), Path(argv[1])
    if not src.is_dir():
        print(f"::error title=detekt::{src} is not a folder", file=sys.stderr)
        return 1
    if out.exists():
        shutil.rmtree(out)
    total = 0
    for path in sorted(src.rglob("*")):
        target = out / path.relative_to(src)
        if path.is_dir():
            target.mkdir(parents=True, exist_ok=True)
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        if path.suffix in (".kt", ".kts"):
            text, n = rewrite(path.read_text(encoding="utf-8"))
            if text.count("\n") != path.read_text(encoding="utf-8").count("\n"):
                print(f"::error title=detekt::rewriting {path} changed its line count", file=sys.stderr)
                return 1
            target.write_text(text, encoding="utf-8")
            total += n
        else:
            shutil.copy2(path, target)
    print(f"serializer shim: rewrote {total} serializer() call(s)")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
