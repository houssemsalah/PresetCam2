import contextlib
import io
import tempfile
import unittest
from pathlib import Path

import serializer_shim as shim


class Rewrite(unittest.TestCase):
    def test_plain_and_qualified_types(self):
        cases = {
            "json.encodeToString(CameraPreset.serializer(), p)":
                "json.encodeToString(kotlinx.serialization.serializer<CameraPreset>(), p)",
            "ListSerializer(CaseResult.serializer())":
                "ListSerializer(kotlinx.serialization.serializer<CaseResult>())",
            "decode(com.presetcam.domain.probe.BurstFormatReport.serializer(), t)":
                "decode(kotlinx.serialization.serializer<com.presetcam.domain.probe.BurstFormatReport>(), t)",
            "x(Outer.Inner.serializer())": "x(kotlinx.serialization.serializer<Outer.Inner>())",
            "JSON.encodeToString(serializer(), this)": "JSON.encodeToString(kotlinx.serialization.serializer(), this)",
        }
        for before, after in cases.items():
            self.assertEqual(shim.rewrite(before), (after, 1), before)

    def test_leaves_other_calls_alone(self):
        for text in ("list.first().serializer()", "Box.serializer(Item.serializer2())", "foo.serializer()",
                     "serializer<Foo>()", "Foo.serializerFor()", "myserializer()"):
            self.assertEqual(shim.rewrite(text), (text, 0), text)

    def test_copies_tree_and_keeps_lines(self):
        with tempfile.TemporaryDirectory() as d:
            src, out = Path(d, "src"), Path(d, "out")
            (src / "a" / "b").mkdir(parents=True)
            (src / "a" / "b" / "X.kt").write_text("val s = X.serializer()\nval t = 1\n")
            (src / "a" / "res.txt").write_text("keep")
            with contextlib.redirect_stdout(io.StringIO()):
                self.assertEqual(shim.main([str(src), str(out)]), 0)
            self.assertEqual((out / "a" / "b" / "X.kt").read_text(),
                             "val s = kotlinx.serialization.serializer<X>()\nval t = 1\n")
            self.assertEqual((out / "a" / "res.txt").read_text(), "keep")
            self.assertEqual((src / "a" / "b" / "X.kt").read_text(), "val s = X.serializer()\nval t = 1\n")

    def test_missing_source_fails(self):
        with tempfile.TemporaryDirectory() as d:
            with contextlib.redirect_stderr(io.StringIO()) as err:
                self.assertEqual(shim.main([str(Path(d, "none")), str(Path(d, "out"))]), 1)
            self.assertIn("is not a folder", err.getvalue())


if __name__ == "__main__":
    unittest.main()
