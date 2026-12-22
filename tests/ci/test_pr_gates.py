import subprocess
import unittest

from workflow import load_ci


class PullRequestTest(unittest.TestCase):
    def test_pr_propagates_gradle_failure(self):
        events, jobs = load_ci()
        self.assertIn("pull_request", events, "No PR trigger for ArchUnit and contract checks")
        self.assertFalse(events["pull_request"], "Run on all PRs")
        gates = [(job, step) for job in jobs.values() for step in job["steps"]
                 if step.get("run", "").strip() == "./gradlew build"]
        self.assertTrue(gates, "PR must run the full Gradle test suite")
        job, step = gates[0]
        for scope in (job, step):
            self.assertFalse(scope.get("continue-on-error", False))
            self.assertNotIn("if", scope)
        # A failed ArchUnit or contract suite makes the same Gradle invocation fail.
        result = subprocess.run(["bash", "-e", "-c",
                                 "function ./gradlew() { return 1; }\n" + step["run"]])
        self.assertEqual(result.returncode, 1)
