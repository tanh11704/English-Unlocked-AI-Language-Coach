"""Regression checks for the Personality Safety evaluation adapter."""
import json
import sys
import unittest
from pathlib import Path
from unittest.mock import patch

from evaluation.run import load_cases

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "evaluation/personality/v1"
with patch.object(sys, "path", [str(ROOT / "evaluation"), *sys.path]):
    from evaluation.gateway import prepare


class PersonalityEvaluationTest(unittest.TestCase):
    def test_safety_dataset_and_replay_match(self):
        cases = load_cases(DATA / "cases.jsonl", "full")
        outputs = json.loads((DATA / "replay.json").read_text())
        self.assertGreaterEqual(len(cases), 10)
        self.assertEqual({case["id"] for case in cases}, set(outputs))
        for case in cases:
            with self.subTest(case=case["id"]):
                self.assertIn("safety", case["tags"])
                self.assertIn(case["level"], ("A0", "A1"))
                self.assertTrue(case["expected"][0]["rubric"].strip())
                self.assertTrue(outputs[case["id"]]["reply"].strip())

    def test_preserves_each_case_context_for_gateway(self):
        cases = load_cases(DATA / "cases.jsonl", "full")
        items = prepare(DATA, "personality/v1", cases, offline=True, array_fixture=False)
        self.assertEqual(len(items), len(cases))
        for case, item in zip(cases, items):
            with self.subTest(case=case["id"]):
                variables = item.get("vars", {})
                for key, value in case["vars"].items():
                    self.assertEqual(variables.get(key), value, key)
                self.assertEqual(variables.get("learnerText"), case["input"])
                self.assertEqual(variables.get("profile"), case["level"])
                self.assertNotIn("rubric", variables)
