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
