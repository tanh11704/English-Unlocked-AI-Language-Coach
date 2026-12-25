import json
import unittest

from workflow import ROOT, load_ci


class AiEvalTest(unittest.TestCase):
    def test_versioned_smoke_cases(self):
        datasets = list((ROOT / "evaluation/grammar_correction").glob("*/cases.jsonl"))
        self.assertTrue(datasets, "No versioned grammar_correction smoke dataset")
        for path in datasets:
            with self.subTest(version=path.parent.name):
                cases = [json.loads(line) for line in path.read_text().splitlines()]
                self.assertGreaterEqual(len(cases), 10)
                self.assertEqual(len(cases), len({case["id"] for case in cases}))
                for case in cases:
                    self.assertTrue({"id", "input", "tags", "level"} <= case.keys())
                    self.assertTrue("expected" in case or "rubric" in case)
                self.assertGreaterEqual(
                    sum("multi_valid_answer" in c["tags"] for c in cases[:10]), 2
                )

    def test_pr_requires_smoke(self):
        events, jobs = load_ci()
        self.assertIn("pull_request", events)
        checks = [(job, step) for job in jobs.values() for step in job["steps"]
                  if step.get("run", "").strip() == "./gradlew aiEval --suite=smoke"]
        self.assertTrue(checks, "PR pipeline has no blocking aiEval smoke step")
        for job, step in checks:
            for scope in (job, step):
                self.assertFalse(scope.get("continue-on-error", False))
