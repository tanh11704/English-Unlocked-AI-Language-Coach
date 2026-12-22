"""AC1 trigger/concurrency, AC2 JDK, AC9 security and speed."""
import re
import unittest

from workflow import ROOT, SCRIPTS, WORKFLOWS, load_workflow, steps_of

WORKFLOW_FILES = ("ci.yml", "api-compat.yml")
TIME_BUDGET_MINUTES = 10


class ConcurrencyTest(unittest.TestCase):
    def test_pr_runs_cancel_each_other_but_main_runs_never_share_a_group(self):
        for name in WORKFLOW_FILES:
            with self.subTest(workflow=name):
                concurrency = load_workflow(name).get("concurrency")
                self.assertIsInstance(concurrency, dict, f"{name}: no concurrency block")
                group = concurrency["group"]
                self.assertIn("github.workflow", group, "group must be scoped by workflow name")
                self.assertIn("github.event.pull_request.number", group, "PR runs must share one group per PR")
                self.assertIn("github.run_id", group, "each main run needs its own group")
                self.assertEqual(
                    "${{ github.event_name == 'pull_request' }}",
                    str(concurrency["cancel-in-progress"]),
                )


class JdkTest(unittest.TestCase):
    def test_setup_java_uses_the_jdk_pinned_in_mise(self):
        mise = (ROOT / "mise.toml").read_text()
        match = re.search(r'^java\s*=\s*"(\w+)-(\d+)', mise, re.MULTILINE)
        self.assertIsNotNone(match, "java not pinned in mise.toml")
        distribution, version = match.groups()
        java = [s for s in steps_of(load_workflow("ci.yml")) if s.get("uses", "").startswith("actions/setup-java@")]
        self.assertEqual(1, len(java))
        self.assertEqual(distribution, java[0]["with"]["distribution"])
        self.assertEqual(version, str(java[0]["with"]["java-version"]))


class SpeedTest(unittest.TestCase):
    def test_gradle_is_cached_by_setup_gradle_not_setup_java(self):
        steps = steps_of(load_workflow("ci.yml"))
        self.assertTrue(any(s.get("uses", "").startswith("gradle/actions/setup-gradle@") for s in steps),
                        "no gradle/actions/setup-gradle step")
        for step in steps:
            if step.get("uses", "").startswith("actions/setup-java@"):
                self.assertNotIn("cache", step.get("with", {}), "setup-java must not cache Gradle")

    def test_setup_gradle_uses_the_open_source_cache_provider(self):
        gradle = [s for s in steps_of(load_workflow("ci.yml"))
                  if s.get("uses", "").startswith("gradle/actions/setup-gradle@")]
        self.assertEqual(1, len(gradle), "no gradle/actions/setup-gradle step")
        self.assertEqual("basic", gradle[0].get("with", {}).get("cache-provider"),
                         "the default 'enhanced' provider is a closed-source library with its own terms")

    def test_gradle_build_cache_and_parallel_execution_enabled(self):
        props = dict(
            line.split("=", 1)
            for line in (ROOT / "gradle.properties").read_text().splitlines()
            if "=" in line and not line.startswith("#")
        )
        self.assertEqual("true", props.get("org.gradle.caching"))
        self.assertEqual("true", props.get("org.gradle.parallel"))

    def test_checkout_is_shallow(self):
        for step in steps_of(load_workflow("ci.yml")):
            if step.get("uses", "").startswith("actions/checkout@"):
                self.assertNotIn(step.get("with", {}).get("fetch-depth"), (0, "0"), "full history is not needed")

    def test_backend_ci_fits_the_pr_time_budget(self):
        jobs = load_workflow("ci.yml").get("jobs", {})
        self.assertEqual(1, len(jobs), "a single job keeps the PR pipeline within one timeout")
        for name in WORKFLOW_FILES:
            for job_name, job in load_workflow(name).get("jobs", {}).items():
                with self.subTest(workflow=name, job=job_name):
                    self.assertLessEqual(int(job.get("timeout-minutes", 360)), TIME_BUDGET_MINUTES)


class SecurityTest(unittest.TestCase):
    def test_every_action_is_pinned_to_a_commit_sha(self):
        for name in WORKFLOW_FILES:
            for step in steps_of(load_workflow(name)):
                if "uses" in step:
                    with self.subTest(workflow=name, uses=step["uses"]):
                        self.assertRegex(step["uses"], r"@[0-9a-f]{40}$")

    def test_no_secret_is_hardcoded(self):
        secret_key = re.compile(r"(PASSWORD|SECRET|TOKEN|ACCESS_KEY)[A-Z_]*\s*[:=]\s*['\"]?([^\s'\"]+)", re.I)
        files = [WORKFLOWS / n for n in WORKFLOW_FILES] + sorted(SCRIPTS.glob("*.sh"))
        for path in files:
            if not path.is_file():
                continue
            for line in path.read_text().splitlines():
                for _, value in secret_key.findall(line):
                    with self.subTest(file=path.name, line=line.strip()):
                        self.assertRegex(value, r"^(\$|\${{)", "secret values must come from variables")


if __name__ == "__main__":
    unittest.main()
