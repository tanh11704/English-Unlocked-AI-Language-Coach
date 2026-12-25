"""Exercise the CLI on an isolated copy of the synthetic dataset."""
import json
import shutil
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

EVALUATION = Path(__file__).resolve().parents[2] / "evaluation"


class EvaluationGateTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.dataset = self.root / "grammar_correction/v1"
        shutil.copytree(EVALUATION / "grammar_correction/v1", self.dataset)
        shutil.copy(EVALUATION / "run.py", self.root)

    def assert_blocked(self, reason):
        result = subprocess.run(
            [sys.executable, "run.py", "--suite=smoke"], cwd=self.root,
            capture_output=True, text=True,
        )
        self.assertNotEqual(result.returncode, 0, f"Accepted {reason}: {result.stdout}")
        self.assertIn(reason, result.stderr)

    def test_missing_input(self):
        path = self.dataset / "cases.jsonl"
        cases = [json.loads(line) for line in path.read_text().splitlines()]
        del cases[0]["input"]
        path.write_text("".join(json.dumps(case) + "\n" for case in cases))
        self.assert_blocked("invalid case")

    def check_metrics(self, reason, **changes):
        baseline = dict(quality={"accuracy": 0.95, "relevance": 0.98},
                        safety_violations=0, schema_rate=1.0, cost=100)
        report = {"baseline": baseline, "candidate": dict(baseline, **changes)}
        (self.dataset / "metrics.json").write_text(json.dumps(report))
        self.assert_blocked(reason)

    def test_regression(self):
        self.check_metrics("regression", quality={"accuracy": 0.93, "relevance": 1.0})

    def test_safety(self):
        self.check_metrics("safety", safety_violations=1)

    def test_schema(self):
        self.check_metrics("schema", schema_rate=0.994)

    def test_cost(self):
        self.check_metrics("cost", cost=121)

    def test_inclusive_limits(self):
        baseline = dict(quality={"accuracy": 0.95}, safety_violations=0,
                        schema_rate=1.0, cost=100)
        candidate = dict(baseline, quality={"accuracy": 0.94}, schema_rate=0.995, cost=120)
        report = {"baseline": baseline, "candidate": candidate}
        (self.dataset / "metrics.json").write_text(json.dumps(report))
        subprocess.run([sys.executable, "run.py", "--suite=smoke"], cwd=self.root, check=True)
