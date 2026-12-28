#!/usr/bin/env python3
"""A lint or detekt baseline may only shrink (docs/design/static-analysis.md).

A baseline lists findings that were in the code before the gate existed, so that they do not block
every build while their owners fix them. It must never become a way to wave a new finding through.
So the current baseline may hold only entries that were in every earlier version of it: an entry
removed once (because the code was fixed) can never come back, and nothing new can be added.

    check_baselines.py --kind lint   app/lint-baseline.xml     earlier/*.xml
    check_baselines.py --kind detekt config/detekt/baseline.xml earlier/*.xml

Exit 0 when the current baseline is within every earlier version, 1 when it is not or a file
cannot be read. With no earlier versions the current file is the first one and is accepted.

Entries are compared without line numbers, which move whenever code above them changes:
lint by (issue id, file, message), detekt by its own baseline id (rule, file and signature).
The same entry may appear more than once (the same finding twice in one file); its count may only
go down too.
"""

from __future__ import annotations

import argparse
import sys
import xml.etree.ElementTree as ET
from collections import Counter
from pathlib import Path

Key = tuple[str, ...]


def lint_entries(path: Path) -> Counter[Key]:
    """Entries of an Android lint baseline (<issues><issue id message><location file/>)."""
    root = ET.parse(path).getroot()
    if root.tag != "issues":
        raise ValueError(f"{path}: not a lint baseline (root <{root.tag}>)")
    found: Counter[Key] = Counter()
    for issue in root.iter("issue"):
        location = issue.find("location")
        file = location.get("file", "") if location is not None else ""
        found[(issue.get("id", ""), file.replace("\\", "/"), issue.get("message", ""))] += 1
    return found


def detekt_entries(path: Path) -> Counter[Key]:
    """Entries of a detekt baseline (<SmellBaseline><CurrentIssues><ID>)."""
    root = ET.parse(path).getroot()
    if root.tag != "SmellBaseline":
        raise ValueError(f"{path}: not a detekt baseline (root <{root.tag}>)")
    found: Counter[Key] = Counter()
    for section in ("CurrentIssues", "ManuallySuppressedIssues"):
        node = root.find(section)
        if node is None:
            continue
        for entry in node.iter("ID"):
            if entry.text and entry.text.strip():
                found[(section, entry.text.strip())] += 1
    return found


READERS = {"lint": lint_entries, "detekt": detekt_entries}


def allowed(earlier: list[Counter[Key]]) -> Counter[Key]:
    """What every earlier version agrees on: each entry at its lowest count."""
    result = Counter(earlier[0])
    for version in earlier[1:]:
        result &= version
    return result


def problems(current: Counter[Key], earlier: list[Counter[Key]]) -> list[str]:
    if not earlier:
        return []
    limit = allowed(earlier)
    out = []
    for key, count in sorted(current.items()):
        if count > limit[key]:
            extra = count - limit[key]
            where = " | ".join(part for part in key if part)
            out.append(f"{extra} entr{'y' if extra == 1 else 'ies'} not in every earlier version: {where}")
    return out


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--kind", choices=sorted(READERS), required=True)
    parser.add_argument("current", type=Path)
    parser.add_argument("earlier", type=Path, nargs="*")
    args = parser.parse_args(argv)
    read = READERS[args.kind]
    try:
        current = read(args.current)
        earlier = [read(p) for p in args.earlier]
    except (OSError, ET.ParseError, ValueError) as e:
        print(f"::error title=Baseline unreadable::{e}")
        return 1
    found = problems(current, earlier)
    total = sum(current.values())
    if found:
        for line in found:
            print(f"::error title={args.kind} baseline grew::{line}")
        print(f"{args.current}: {len(found)} kind(s) of entry added; a baseline may only shrink. "
              "Fix the finding, or suppress it in the code with the reason.")
        return 1
    print(f"{args.current}: {total} entries, within all {len(earlier)} earlier version(s).")
    return 0


if __name__ == "__main__":
    sys.exit(main())
