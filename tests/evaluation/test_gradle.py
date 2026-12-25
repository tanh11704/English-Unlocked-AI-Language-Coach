import subprocess
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]


class GradleEvalTest(unittest.TestCase):
    def test_exposes_ai_eval(self):
        tasks = subprocess.check_output(
            ["./gradlew", "-q", "tasks", "--all"], cwd=ROOT, text=True
        )
        self.assertTrue(any(line.split()[:1] == ["aiEval"] for line in tasks.splitlines()),
                        "Root Gradle task list does not expose aiEval")
