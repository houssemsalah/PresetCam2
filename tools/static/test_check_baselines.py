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


if __name__ == "__main__":
    unittest.main()
