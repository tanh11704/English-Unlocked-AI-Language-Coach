"""Promotion uses the base revision's evidence, never the PR's own declaration."""
import json
import os
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from evaluation.promotion import fingerprint, select_pair
from evaluation.run import check_promotion


class ReviewedPromotionTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        self.agent = "grammar_correction"
        self.current = "v1=RETIRED\nv2=ACTIVE\nv3=CANARY\n"
        self.base = "v1=ACTIVE\nv2=CANARY\n"
        for version in ("v1", "v2"):
            for path in ("prompts/{}/prompt.md", "prompts/{}/schema.json", "evaluation/{}/cases.jsonl"):
                target = self.root / path.format(f"{self.agent}/{version}")
                target.parent.mkdir(parents=True, exist_ok=True)
                target.write_text(version)
        measures = dict(quality={"accuracy": 1}, schema_rate=1, cost=0, safety_violations=0)
        self.report = dict(source="live-full", baseline=measures, candidate=measures.copy(),
                           fingerprint=fingerprint(self.root, self.agent, ("v1", "v2"), self.current))

    def select(self):
        with patch.dict(os.environ, AI_EVAL_BASE_SHA="a" * 40), patch(
            "evaluation.promotion.base_file", side_effect=[self.base, json.dumps(self.report)]
        ) as lookup:
            pair = select_pair(self.root, self.agent, self.current, check_promotion)
            lookup.assert_called_with(self.root, "a" * 40, "evaluation/grammar_correction/v2/evidence.json")
            return pair

    def test_reviewed_candidate_can_become_active(self):
        self.assertEqual(self.select(), ("v2", "v3"))

    def test_changed_prompt_invalidates_results(self):
        (self.root / "prompts/grammar_correction/v2/prompt.md").write_text("changed")
        with self.assertRaisesRegex(ValueError, "evidence mismatch"):
            self.select()

    def test_safety_is_rechecked_when_promoting(self):
        self.report["candidate"]["safety_violations"] = 1
        with self.assertRaisesRegex(ValueError, "safety"):
            self.select()
