import unittest

from workflow import load_ci


class PipelineTest(unittest.TestCase):
    def test_backend_pipeline(self):
        events, jobs = load_ci()
        self.assertIn("main", events.get("push", {}).get("branches", []),
                      "No CI pipeline on push to main")
        steps = [step for job in jobs.values() for step in job["steps"]]
        self.assertTrue(any(step.get("uses", "").startswith("actions/setup-java@")
                            and str(step["with"]["java-version"]) == "21" for step in steps))
        commands = [step.get("run", "").strip() for step in steps]
        # Root build runs unit, FlywayMigrationTest, ArchUnit and contract suites.
        self.assertIn("./gradlew build", commands)

    def test_claude_hook_tests_gate_the_pipeline(self):
        _, jobs = load_ci()
        hook_tests = "python3 -m unittest discover -s .claude/hooks -p 'test_*.py' -v"
        gates = [(job, i, step) for job in jobs.values() for i, step in enumerate(job["steps"])
                 if step.get("run", "").strip() == hook_tests]
        self.assertEqual(1, len(gates), "CI must run the Claude hook and workflow tests once")
        job, index, step = gates[0]
        self.assertFalse(step.get("continue-on-error", False))
        self.assertNotIn("if", step)
        # Fail fast before the slow Gradle build.
        build = next(i for i, s in enumerate(job["steps"]) if s.get("run", "").strip() == "./gradlew build")
        self.assertLess(index, build)
