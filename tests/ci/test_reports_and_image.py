"""AC3 test reports and AC6 image build + smoke test in the backend pipeline."""
import unittest

from workflow import load_workflow, step_index, steps_of

HEAD_SHA = "github.event.pull_request.head.sha || github.sha"


def runs(command):
    return lambda step: command in step.get("run", "")


class TestReportTest(unittest.TestCase):
    def test_reports_are_uploaded_even_when_tests_fail(self):
        steps = steps_of(load_workflow("ci.yml"))
        upload = [s for s in steps if s.get("uses", "").startswith("actions/upload-artifact@")]
        self.assertEqual(1, len(upload), "test reports are not uploaded")
        step = upload[0]
        self.assertIn("!cancelled()", step.get("if", ""), "must run after a failed build")
        self.assertIn("build/reports/tests", step["with"]["path"])
        self.assertEqual(7, int(step["with"]["retention-days"]))
        self.assertGreater(step_index(steps, lambda s: s is step), step_index(steps, runs("./gradlew build")))


class ImageTest(unittest.TestCase):
    def test_image_is_built_after_verification_and_tagged_with_head_sha(self):
        steps = steps_of(load_workflow("ci.yml"))
        build = step_index(steps, runs("./gradlew build"))
        image = step_index(steps, runs(":app:bootBuildImage"))
        self.assertGreaterEqual(build, 0)
        self.assertGreater(image, build, "image must wait for build, tests, ArchUnit and contract rules")
        step = steps[image]
        self.assertNotIn("if", step, "PRs build the image too")
        self.assertIn("--imageName", step["run"])
        self.assertIn(HEAD_SHA, str(step.get("env", {})), "tag must be the PR head SHA, not the merge commit")
        self.assertNotIn("--publishImage", step["run"])
        self.assertNotIn("docker push", str(steps))

    def test_smoke_test_runs_the_built_image(self):
        steps = steps_of(load_workflow("ci.yml"))
        image = step_index(steps, runs(":app:bootBuildImage"))
        smoke = step_index(steps, runs(".github/scripts/smoke-test.sh"))
        self.assertGreaterEqual(smoke, 0, "no smoke test step")
        self.assertGreater(smoke, image)
        self.assertNotIn("if", steps[smoke])


if __name__ == "__main__":
    unittest.main()
