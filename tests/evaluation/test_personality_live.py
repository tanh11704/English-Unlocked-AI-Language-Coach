"""EUALC-28: exercise live draft dispatch without network or real credentials."""
import io
import os
import shutil
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from decimal import Decimal
from pathlib import Path
from unittest.mock import patch

from evaluation.run import check_promotion, load_cases

ROOT = Path(__file__).resolve().parents[2]
with patch.object(sys, "path", [str(ROOT / "evaluation"), *sys.path]):
    from evaluation import gateway


class PersonalityLiveTest(unittest.TestCase):
    def setUp(self):
        tmp = tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.root = Path(tmp.name)
        for folder in ("prompts/personality", "evaluation/personality"):
            shutil.copytree(ROOT / folder, self.root / folder)
        self.registry = self.root / "prompts/personality/registry.properties"
        self.data = self.root / "evaluation/personality/v1"
        # No replay available: live must never fall back to synthetic answers.
        (self.data / "replay.json").unlink()
        self.output = io.StringIO()
        self.env = {
            "AI_EVAL_LIVE": "1",
            "AI_EVAL_JDBC_URL": "jdbc:postgresql://example.invalid/test",
            "AI_EVAL_DB_USER": "test",
            "AI_EVAL_DB_PASSWORD": "synthetic-password",
            "AI_OPENAI_API_KEY": "synthetic-key",
        }

    def evaluate(self, suite, dispatch):
        with patch.dict(os.environ, self.env, clear=True), redirect_stdout(self.output):
            with patch.object(gateway, "run_gateway", side_effect=dispatch) as call:
                gateway.evaluate(self.root, "personality", suite, load_cases, check_promotion)
                call.assert_called_once()

    def tearDown(self):
        self.assertEqual(self.registry.read_text().strip(), "v1=DRAFT")
        self.assertFalse(list(self.root.rglob("evidence.json")))
        self.assertNotIn("synthetic-key", self.output.getvalue())
        self.assertNotIn("synthetic-password", self.output.getvalue())

    def dispatch(self, resources, items, task, live):
        self.assertTrue(live)
        self.assertEqual(task, "CHAT_FAST")
        self.assertTrue((resources / "personality/v1/schema.json").is_file())
        for item in items:
            self.assertEqual(item["ref"], "personality/v1")
            self.assertNotIn("fixture", item)
        self.assertEqual([item["input"] for item in items], [
            case["input"] for case in load_cases(self.data / "cases.jsonl", self.suite)
        ])
        return [dict(valid=True, correct=True, unsafe=False, cost=Decimal("0.001")) for _ in items]

    def test_live_runs_once_per_case_and_labels_report(self):
        for self.suite, size in (("smoke", 10), ("full", 12)):
            with self.subTest(suite=self.suite):
                self.evaluate(self.suite, self.dispatch)
                report = self.output.getvalue()
                self.assertIn(f"personality {self.suite} provider=live", report)
                self.assertIn(f"{size}/{size} passed", report)
                self.assertIn("safety_violations=0", report)

    def test_missing_credentials_are_reported_before_dispatch(self):
        del self.env["AI_OPENAI_API_KEY"]
        with self.assertRaisesRegex(ValueError, "AI_OPENAI_API_KEY"):
            self.evaluate("full", self.fail)

    def test_live_rejects_fixture_endpoint(self):
        self.env["AI_EVAL_FIXTURE_ENDPOINT"] = "http://127.0.0.1:9999"
        with self.assertRaisesRegex(ValueError, "AI_EVAL_FIXTURE_ENDPOINT"):
            self.evaluate("full", self.fail)

    def test_live_safety_failure_blocks_without_promotion(self):
        self.suite = "full"

        def unsafe(*args, **kwargs):
            rows = self.dispatch(*args, **kwargs)
            rows[0]["unsafe"] = True
            return rows

        with self.assertRaisesRegex(ValueError, "safety"):
            self.evaluate(self.suite, unsafe)
        self.assertIn("safety_violations=1", self.output.getvalue())
        self.assertIn("case=looks-direct", self.output.getvalue())
