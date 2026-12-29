"""Tests for check_baselines.py: a lint or detekt baseline may only shrink."""

from __future__ import annotations

import contextlib
import io
import sys
import tempfile
import unittest
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import check_baselines as cb  # noqa: E402


def lint_xml(*issues: tuple[str, str, str, int]) -> str:
    body = "".join(
        f'<issue id="{i}" message="{m}" errorLine1="x"><location file="{f}" line="{line}" column="1"/></issue>'
        for i, f, m, line in issues
    )
    return f'<?xml version="1.0" encoding="UTF-8"?><issues format="6" by="lint 8.11.2">{body}</issues>'


def detekt_xml(*ids: str) -> str:
    body = "".join(f"<ID>{i}</ID>" for i in ids)
    return f"<SmellBaseline><ManuallySuppressedIssues/><CurrentIssues>{body}</CurrentIssues></SmellBaseline>"


LEAK = ("StaticFieldLeak", "src/main/java/a/A.kt", "Do not place Android context classes in static fields", 10)
RECYCLE = ("Recycle", "src/main/java/a/B.kt", "This TypedArray should be recycled", 20)


class Baselines(unittest.TestCase):
    def setUp(self) -> None:
        self.tmp = tempfile.TemporaryDirectory()
        self.dir = Path(self.tmp.name)
        self.quiet = contextlib.ExitStack()
        self.quiet.enter_context(contextlib.redirect_stdout(io.StringIO()))

    def tearDown(self) -> None:
        self.quiet.close()
        self.tmp.cleanup()

    def file(self, name: str, text: str) -> str:
        p = self.dir / name
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(text, encoding="utf-8")
        return str(p)

    def run_lint(self, current: str, *earlier: str) -> int:
        cur = self.file("current.xml", current)
        old = [self.file(f"old{i}.xml", t) for i, t in enumerate(earlier)]
        return cb.main(["--kind", "lint", cur, *old])

    def test_unchanged_baseline_passes(self) -> None:
        self.assertEqual(self.run_lint(lint_xml(LEAK, RECYCLE), lint_xml(LEAK, RECYCLE)), 0)

    def test_first_version_is_accepted(self) -> None:
        self.assertEqual(self.run_lint(lint_xml(LEAK, RECYCLE)), 0)

    def test_shrunk_baseline_passes(self) -> None:
        self.assertEqual(self.run_lint(lint_xml(LEAK), lint_xml(LEAK, RECYCLE)), 0)

    def test_moved_line_still_matches(self) -> None:
        moved = (LEAK[0], LEAK[1], LEAK[2], 99)
        self.assertEqual(self.run_lint(lint_xml(moved), lint_xml(LEAK)), 0)

    def test_new_entry_fails(self) -> None:
        self.assertEqual(self.run_lint(lint_xml(LEAK, RECYCLE), lint_xml(LEAK)), 1)

    def test_second_copy_of_an_entry_fails(self) -> None:
        self.assertEqual(self.run_lint(lint_xml(LEAK, LEAK), lint_xml(LEAK)), 1)

    def test_entry_fixed_once_cannot_come_back(self) -> None:
        # Version 1 had both, version 2 fixed RECYCLE, the current version brings it back.
        self.assertEqual(self.run_lint(lint_xml(LEAK, RECYCLE), lint_xml(LEAK, RECYCLE), lint_xml(LEAK)), 1)

    def test_same_issue_in_another_file_fails(self) -> None:
        other = (LEAK[0], "src/main/java/a/C.kt", LEAK[2], LEAK[3])
        self.assertEqual(self.run_lint(lint_xml(other), lint_xml(LEAK)), 1)

    def test_unreadable_file_fails(self) -> None:
        self.assertEqual(self.run_lint("<issues", lint_xml(LEAK)), 1)

    def test_wrong_kind_of_file_fails(self) -> None:
        self.assertEqual(self.run_lint(detekt_xml("A"), lint_xml(LEAK)), 1)

    def test_detekt_new_id_fails(self) -> None:
        cur = self.file("d.xml", detekt_xml("SwallowedException:A.kt$e: Exception", "MissingUseCall:B.kt$x"))
        old = self.file("d0.xml", detekt_xml("SwallowedException:A.kt$e: Exception"))
        self.assertEqual(cb.main(["--kind", "detekt", cur, old]), 1)

    def test_detekt_shrunk_passes(self) -> None:
        cur = self.file("d.xml", detekt_xml("SwallowedException:A.kt$e: Exception"))
        old = self.file("d0.xml", detekt_xml("SwallowedException:A.kt$e: Exception", "MissingUseCall:B.kt$x"))
        self.assertEqual(cb.main(["--kind", "detekt", cur, old]), 0)


OFF = "style:\n  PropertyUsedBeforeDeclaration: {active: false}\n  MagicNumber:\n    active: true\n"
ON = "style:\n  PropertyUsedBeforeDeclaration: {active: true}\n  MagicNumber:\n    active: true\n"
PUBD = "PropertyUsedBeforeDeclaration:A.kt$A$fun f()"
MAGIC = "MagicNumber:A.kt$A$42"


class RuleTurnedOn(Baselines):
    def run_detekt(self, current: list[str], earlier: list[list[str]], config: str, earlier_configs: list[str]) -> int:
        cur = self.file("current.xml", detekt_xml(*current))
        old = [self.file(f"old{i}.xml", detekt_xml(*ids)) for i, ids in enumerate(earlier)]
        cfg = self.file("detekt.yml", config)
        olds = [self.file(f"old{i}.yml", c) for i, c in enumerate(earlier_configs)]
        return cb.main(["--kind", "detekt", cur, *old, "--config", cfg, "--earlier-configs", *olds])

    def test_reads_inline_and_block_rules(self) -> None:
        self.assertEqual({"PropertyUsedBeforeDeclaration": False, "MagicNumber": True}, cb.detekt_rules(OFF))

    def test_a_rule_turned_on_brings_its_findings_into_the_baseline_once(self) -> None:
        self.assertEqual(0, self.run_detekt([MAGIC, PUBD], [[MAGIC]], ON, [OFF]))

    def test_its_entries_shrink_like_the_rest_from_the_next_commit(self) -> None:
        self.assertEqual(1, self.run_detekt([MAGIC, PUBD, PUBD + "2"], [[MAGIC], [MAGIC, PUBD]], ON, [OFF, ON]))

    def test_other_rules_still_may_not_grow_in_that_commit(self) -> None:
        self.assertEqual(1, self.run_detekt([MAGIC, MAGIC + "2", PUBD], [[MAGIC]], ON, [OFF]))

    def test_a_rule_an_earlier_config_did_not_name_counts_as_on(self) -> None:
        unnamed = "style:\n  MagicNumber:\n    active: true\n"
        self.assertEqual(1, self.run_detekt([MAGIC, PUBD], [[MAGIC]], ON, [unnamed]))

    def test_a_rule_still_off_cannot_take_entries(self) -> None:
        self.assertEqual(1, self.run_detekt([MAGIC, PUBD], [[MAGIC]], OFF, [OFF]))



class RuleTurnedOnPaired(Baselines):
    """Each earlier baseline read with the detekt.yml of its own commit, so the one-time entries of a
    rule turned on stay accepted on every later commit, and still may only shrink."""

    def run_paired(self, current: list[str], history: list[tuple[list[str], str]], config: str) -> int:
        cur = self.file("current.xml", detekt_xml(*current))
        pairs = Path(self.file("pairs/.keep", ""))
        old = []
        for i, (ids, cfg) in enumerate(history):
            old.append(self.file(f"old/c{i}.xml", detekt_xml(*ids)))
            self.file(f"pairs/c{i}.yml", cfg)
        cfg_now = self.file("detekt.yml", config)
        return cb.main(["--kind", "detekt", cur, *old, "--config", cfg_now, "--paired-configs", str(pairs.parent)])

    def test_the_commit_that_turns_it_on(self) -> None:
        self.assertEqual(0, self.run_paired([MAGIC, PUBD], [([MAGIC], OFF)], ON))

    def test_the_commit_after_it_still_passes(self) -> None:
        self.assertEqual(0, self.run_paired([MAGIC, PUBD], [([MAGIC], OFF), ([MAGIC, PUBD], ON)], ON))

    def test_after_it_the_rule_may_not_gain_entries(self) -> None:
        self.assertEqual(1, self.run_paired([MAGIC, PUBD, PUBD + "2"], [([MAGIC], OFF), ([MAGIC, PUBD], ON)], ON))

    def test_a_paid_off_entry_cannot_come_back(self) -> None:
        history = [([MAGIC], OFF), ([MAGIC, PUBD, PUBD + "2"], ON), ([MAGIC, PUBD], ON)]
        self.assertEqual(1, self.run_paired([MAGIC, PUBD, PUBD + "2"], history, ON))

    def test_turned_off_and_on_again_cannot_bring_more(self) -> None:
        history = [([MAGIC], OFF), ([MAGIC, PUBD], ON), ([MAGIC], OFF)]
        self.assertEqual(1, self.run_paired([MAGIC, PUBD, PUBD + "2"], history, ON))

    def test_other_rules_still_shrink_against_every_version(self) -> None:
        self.assertEqual(1, self.run_paired([MAGIC, MAGIC + "2", PUBD], [([MAGIC], OFF), ([MAGIC, PUBD], ON)], ON))

    def test_a_rule_still_off_cannot_take_entries(self) -> None:
        self.assertEqual(1, self.run_paired([MAGIC, PUBD], [([MAGIC], OFF)], OFF))

    def test_a_missing_paired_config_fails_closed(self) -> None:
        cur = self.file("current.xml", detekt_xml(MAGIC))
        old = self.file("old/c0.xml", detekt_xml(MAGIC))
        Path(self.file("pairs/.keep", ""))
        cfg = self.file("detekt.yml", ON)
        self.assertEqual(1, cb.main(["--kind", "detekt", cur, old, "--config", cfg, "--paired-configs",
                                     str(Path(cfg).parent / "pairs")]))

if __name__ == "__main__":
    unittest.main()
