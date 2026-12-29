#!/usr/bin/env python3
"""A lint or detekt baseline may only shrink (docs/design/static-analysis.md).

A baseline lists findings that were in the code before the gate existed, so that they do not block
every build while their owners fix them. It must never become a way to wave a new finding through.
So the current baseline may hold only entries that were in every earlier version of it: an entry
removed once (because the code was fixed) can never come back, and nothing new can be added.

    check_baselines.py --kind lint   app/lint-baseline.xml     earlier/*.xml
    check_baselines.py --kind detekt config/detekt/baseline.xml earlier/*.xml \
        [--config config/detekt/detekt.yml --paired-configs earlier-configs/]

One exception, for detekt only: when a rule is turned on that was off in every earlier version, the
findings it brings may enter the baseline (they were in the code before; the rule only starts
looking now). To make that hold on every later commit too, each earlier baseline is read with the
detekt.yml of the same commit (`--paired-configs DIR`: `DIR/<name of the baseline file>.yml`, empty
when that commit had none): a rule's entries are compared only with the baseline versions whose
config had the rule on. While no earlier version had it on, its entries are accepted if it is on now
(the commit that turns it on); once one version had it on, they may only shrink from that version.
A rule is "off" in a config only where it says `active: false`; a rule a config does not name
counts as on (detekt's default for most rules), so no entry slips in.

Exit 0 when the current baseline is within every earlier version, 1 when it is not or a file
cannot be read. With no earlier versions the current file is the first one and is accepted.

Entries are compared without line numbers, which move whenever code above them changes:
lint by (issue id, file, message), detekt by its own baseline id (rule, file and signature).
The same entry may appear more than once (the same finding twice in one file); its count may only
go down too.
"""

from __future__ import annotations

import argparse
import re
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

RULE_INLINE = re.compile(r"^  ([A-Za-z]+):\s*\{[^}]*\bactive:\s*(true|false)\b")
RULE_BLOCK = re.compile(r"^  ([A-Za-z]+):\s*$")
ACTIVE_LINE = re.compile(r"^    active:\s*(true|false)\b")


def detekt_rules(text: str) -> dict[str, bool]:
    """Rule name to its 'active' value in a detekt.yml (rules sit two spaces in, under their rule set)."""
    rules: dict[str, bool] = {}
    pending: str | None = None
    for line in text.splitlines():
        if line.lstrip().startswith("#") or not line.strip():
            continue
        m = RULE_INLINE.match(line)
        if m:
            rules[m.group(1)] = m.group(2) == "true"
            pending = None
            continue
        m = RULE_BLOCK.match(line)
        if m:
            pending = m.group(1)
            continue
        m = ACTIVE_LINE.match(line)
        if m and pending:
            rules[pending] = m.group(1) == "true"
            pending = None
            continue
        if not line.startswith("    "):
            pending = None
    return rules


def newly_on(now: dict[str, bool], earlier: list[dict[str, bool]]) -> set[str]:
    """Rules on now that every earlier config had explicitly off."""
    if not earlier:
        return set()
    return {rule for rule, on in now.items() if on and all(cfg.get(rule) is False for cfg in earlier)}


def rule_of(key: Key) -> str:
    """The rule of a detekt baseline entry: its id starts with the rule name and a colon."""
    return key[-1].split(":", 1)[0]


def allowed(earlier: list[Counter[Key]]) -> Counter[Key]:
    """What every earlier version agrees on: each entry at its lowest count."""
    result = Counter(earlier[0])
    for version in earlier[1:]:
        result &= version
    return result


def problems(current: Counter[Key], earlier: list[Counter[Key]], seeding: set[str] | None = None,
             rules_now: dict[str, bool] | None = None, earlier_rules: list[dict[str, bool]] | None = None) -> list[str]:
    """Entries over what every earlier version allows. With EARLIER_RULES (the config of each
    earlier version, same order), a rule's entries count only the versions that had the rule on."""
    if not earlier:
        return []
    limit = allowed(earlier)
    per_rule: dict[str, Counter[Key] | None] = {}
    out = []
    for key, count in sorted(current.items()):
        if seeding and rule_of(key) in seeding:
            continue
        if earlier_rules is not None and rules_now is not None:
            rule = rule_of(key)
            if rule not in per_rule:
                on = [v for v, cfg in zip(earlier, earlier_rules) if cfg.get(rule) is not False]
                if on:
                    per_rule[rule] = allowed(on)
                elif rules_now.get(rule) is True:
                    per_rule[rule] = None  # turned on now: its entries come in once
                else:
                    per_rule[rule] = limit
            rule_limit = per_rule[rule]
            if rule_limit is None:
                continue
            if count > rule_limit[key]:
                extra = count - rule_limit[key]
                where = " | ".join(part for part in key if part)
                out.append(f"{extra} entr{'y' if extra == 1 else 'ies'} not in every earlier version: {where}")
            continue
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
    parser.add_argument("--config", type=Path, help="detekt.yml now (detekt only)")
    parser.add_argument("--earlier-configs", type=Path, nargs="*", default=[],
                        help="every earlier detekt.yml, unpaired (a rule off in all of them may seed once)")
    parser.add_argument("--paired-configs", type=Path,
                        help="folder with the detekt.yml of each earlier baseline's commit, named after it")
    args = parser.parse_args(argv)
    read = READERS[args.kind]
    try:
        current = read(args.current)
        earlier = [read(p) for p in args.earlier]
        seeding: set[str] = set()
        rules_now: dict[str, bool] | None = None
        earlier_rules: list[dict[str, bool]] | None = None
        if args.kind == "detekt" and args.config:
            rules_now = detekt_rules(args.config.read_text(encoding="utf-8"))
            if args.paired_configs is not None:
                earlier_rules = []
                for p in args.earlier:
                    cfg = args.paired_configs / (p.stem + ".yml")
                    if not cfg.is_file():
                        raise ValueError(f"{cfg}: no detekt.yml for the earlier baseline {p.name}")
                    earlier_rules.append(detekt_rules(cfg.read_text(encoding="utf-8")))
                seeding = {r for r, on in rules_now.items() if on and earlier_rules
                           and all(c.get(r) is False for c in earlier_rules)}
            else:
                seeding = newly_on(rules_now, [detekt_rules(p.read_text(encoding="utf-8")) for p in args.earlier_configs])
    except (OSError, ET.ParseError, ValueError) as e:
        print(f"::error title=Baseline unreadable::{e}")
        return 1
    for rule in sorted(seeding):
        n = sum(c for k, c in current.items() if rule_of(k) == rule)
        print(f"::notice title=detekt rule turned on::{rule} is on in this commit and was off in every earlier "
              f"detekt.yml: its {n} baseline entries are accepted once, and may only shrink from the next commit on")
    found = problems(current, earlier, seeding, rules_now if earlier_rules is not None else None, earlier_rules)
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
