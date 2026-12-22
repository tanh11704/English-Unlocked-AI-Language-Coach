"""AC5 breaking-change gate in its own workflow, with the breaking-change-approved label escape hatch."""
import os
import re
import stat
import subprocess
import tempfile
import unittest
from pathlib import Path

from workflow import ROOT, SCRIPTS, load_workflow, step_index, steps_of

SCRIPT = SCRIPTS / "openapi-compat.sh"
SELFTEST = SCRIPTS / "oasdiff-selftest.sh"
LEVELS = ROOT / ".github/oasdiff/severity-levels.txt"
CASES = ROOT / "tests/ci/oasdiff/cases"
LABEL = "breaking-change-approved"
BREAKING, TOOL_ERROR = 1, 2

# Mimics oasdiff. 'breaking' exits with STUB_EXIT only when --fail-on is given (like the real tool);
# STUB_TOOL_ERROR makes every call fail the way oasdiff does on unreadable specs (exit >= 100).
STUB = """#!/usr/bin/env bash
echo "$*" >> "$STUB_LOG"
if [[ -n "${STUB_TOOL_ERROR:-}" ]]; then exit "$STUB_TOOL_ERROR"; fi
if [[ "$1" == breaking && " $* " == *" --fail-on "* ]]; then exit "$STUB_EXIT"; fi
if [[ "$1" == changelog ]]; then echo "changelog-output"; fi
exit 0
"""


def make_stub(directory):
    stub = Path(directory) / "oasdiff"
    stub.write_text(STUB)
    stub.chmod(stub.stat().st_mode | stat.S_IEXEC)
    log = Path(directory) / "calls.log"
    log.touch()
    return stub, log


def gh_event_switch(expression, event_name):
    """Evaluate `${{ github.event_name == '<x>' && <a> || <b> }}` with GitHub's falsy rules (0 is falsy)."""
    match = re.fullmatch(r"\$\{\{\s*github\.event_name\s*==\s*'(\w+)'\s*&&\s*(\w+)\s*\|\|\s*(\w+)\s*\}\}",
                         str(expression).strip())
    if not match:
        raise AssertionError(f"expected an event_name && a || b expression, got {expression!r}")
    literal, when_true, otherwise = (int(v) if v.isdigit() else v for v in match.groups())
    left = when_true if event_name == literal else False
    return left if left not in (False, 0, "", None) else otherwise


def severity_overrides():
    return [line.split()[0] for line in LEVELS.read_text().splitlines() if line.strip()]


class EventSwitchTest(unittest.TestCase):
    def test_zero_is_falsy_so_the_push_first_form_never_yields_zero(self):
        self.assertEqual(2, gh_event_switch("${{ github.event_name == 'push' && 0 || 2 }}", "push"))
        self.assertEqual(0, gh_event_switch("${{ github.event_name == 'pull_request' && 2 || 0 }}", "push"))


class WorkflowTest(unittest.TestCase):
    def setUp(self):
        self.workflow = load_workflow("api-compat.yml")
        self.assertTrue(self.workflow, "api-compat.yml is missing")

    def test_only_this_workflow_reacts_to_labels(self):
        types = self.workflow["on"]["pull_request"]["types"]
        self.assertTrue({"opened", "synchronize", "reopened", "labeled", "unlabeled"} <= set(types))
        self.assertIn("main", self.workflow["on"]["push"]["branches"])
        self.assertNotIn("types", load_workflow("ci.yml")["on"].get("pull_request") or {})

    def test_job_is_never_skipped(self):
        for job in self.workflow["jobs"].values():
            self.assertNotIn("if", job, "a skipped job counts as a passing required check")

    def test_compares_merge_commit_with_first_parent_or_previous_main(self):
        steps = steps_of(self.workflow)
        checkout = next(s for s in steps if s.get("uses", "").startswith("actions/checkout@"))
        depth = checkout["with"]["fetch-depth"]
        self.assertEqual(2, gh_event_switch(depth, "pull_request"), "HEAD^1 must be available on PRs")
        self.assertEqual(0, gh_event_switch(depth, "push"), "full history so github.event.before is reachable")
        gate = next(s for s in steps if "openapi-compat.sh" in s.get("run", ""))
        env = gate["env"]
        self.assertIn("HEAD^1", env["BASE_REF"])
        self.assertIn("github.event.before", env["BASE_REF"])
        self.assertIn(f"'{LABEL}'", env["APPROVED_LABEL"])

    def test_installs_pinned_and_verified_oasdiff(self):
        install = next((s for s in steps_of(self.workflow) if "oasdiff_1.46.0_linux_amd64" in s.get("run", "")), None)
        self.assertIsNotNone(install, "oasdiff 1.46.0 not installed")
        self.assertIn("sha256sum -c", install["run"])

    def test_real_oasdiff_selftest_runs_between_install_and_gate(self):
        steps = steps_of(self.workflow)
        install = step_index(steps, lambda s: "oasdiff_1.46.0_linux_amd64" in s.get("run", ""))
        selftest = step_index(steps, lambda s: "oasdiff-selftest.sh" in s.get("run", ""))
        gate = step_index(steps, lambda s: "openapi-compat.sh" in s.get("run", ""))
        self.assertGreaterEqual(selftest, 0, "severity levels are never exercised with the real oasdiff")
        self.assertTrue(install < selftest < gate)


class SeverityLevelsTest(unittest.TestCase):
    def setUp(self):
        self.assertTrue(LEVELS.is_file(), "severity levels file is missing")

    def test_removing_an_optional_response_field_is_an_error(self):
        self.assertIn("response-optional-property-removed ERR", LEVELS.read_text().splitlines())

    def test_removing_request_fields_and_query_parameters_is_an_error(self):
        lines = LEVELS.read_text().splitlines()
        self.assertIn("request-property-removed ERR", lines)
        self.assertIn("request-parameter-removed ERR", lines)

    def test_every_override_has_a_breaking_fixture(self):
        for check in severity_overrides():
            with self.subTest(check=check):
                self.assertTrue((CASES / f"{check}.breaking.yaml").is_file(), f"no fixture proves {check}")


class SelftestScriptTest(unittest.TestCase):
    def test_fails_when_oasdiff_does_not_classify_fixtures_as_expected(self):
        self.assertTrue(SELFTEST.is_file(), f"{SELFTEST.name} is missing")
        for label, stub_exit in (("never breaking", "0"), ("always breaking", "1")):
            with self.subTest(stub=label), tempfile.TemporaryDirectory() as tmp:
                stub, log = make_stub(tmp)
                env = dict(os.environ, OASDIFF=str(stub), STUB_LOG=str(log), STUB_EXIT=stub_exit)
                env.pop("GITHUB_STEP_SUMMARY", None)
                result = subprocess.run(["bash", str(SELFTEST)], cwd=ROOT, env=env, capture_output=True, text=True)
                self.assertNotEqual(0, result.returncode, result.stdout)


class BackendCiTest(unittest.TestCase):
    def test_backend_ci_no_longer_runs_oasdiff(self):
        self.assertNotIn("oasdiff", str(steps_of(load_workflow("ci.yml"))), "the gate lives in api-compat.yml")


class GateScriptTest(unittest.TestCase):
    def run_gate(self, event, base_ref="HEAD", approved="false", breaking=True, tool_error=None):
        self.assertTrue(SCRIPT.is_file(), f"{SCRIPT.name} is missing")
        with tempfile.TemporaryDirectory() as tmp:
            stub, log = make_stub(tmp)
            summary = Path(tmp) / "summary.md"
            env = dict(os.environ, EVENT_NAME=event, BASE_REF=base_ref, APPROVED_LABEL=approved,
                       OASDIFF=str(stub), STUB_LOG=str(log), STUB_EXIT="1" if breaking else "0",
                       GITHUB_STEP_SUMMARY=str(summary))
            for key in ("BASE_SPEC_FILE", "REVISION_SPEC_FILE", "STUB_TOOL_ERROR"):
                env.pop(key, None)
            if tool_error:
                env["STUB_TOOL_ERROR"] = str(tool_error)
            result = subprocess.run(["bash", str(SCRIPT)], cwd=ROOT, env=env, capture_output=True, text=True)
            calls = log.read_text().splitlines()
            return result.returncode, calls, summary.read_text() if summary.exists() else ""

    def breaking_call(self, calls):
        return next((c for c in calls if c.startswith("breaking ")), "")

    def test_pr_without_label_fails_on_breaking_change(self):
        code, calls, _ = self.run_gate("pull_request")
        self.assertEqual(BREAKING, code)
        self.assertIn("--fail-on ERR", self.breaking_call(calls))
        self.assertIn(f"--severity-levels {LEVELS.relative_to(ROOT)}", self.breaking_call(calls))

    def test_pr_without_label_passes_compatible_change(self):
        code, _, _ = self.run_gate("pull_request", breaking=False)
        self.assertEqual(0, code)

    def test_pr_with_label_reports_without_failing(self):
        code, calls, _ = self.run_gate("pull_request", approved="true")
        self.assertEqual(0, code)
        self.assertTrue(self.breaking_call(calls), "diff must still be printed")
        self.assertNotIn("--fail-on", self.breaking_call(calls))

    def test_push_to_main_only_reports(self):
        code, calls, _ = self.run_gate("push")
        self.assertEqual(0, code)
        self.assertNotIn("--fail-on", self.breaking_call(calls))

    def test_changelog_is_visible_in_the_job_summary(self):
        _, _, summary = self.run_gate("pull_request", breaking=False)
        self.assertIn("changelog-output", summary)

    def test_first_push_without_previous_commit_is_skipped(self):
        code, calls, _ = self.run_gate("push", base_ref="0" * 40)
        self.assertEqual(0, code)
        self.assertEqual([], calls)

    def test_pr_without_base_commit_fails(self):
        code, calls, _ = self.run_gate("pull_request", base_ref="0" * 40)
        self.assertEqual(TOOL_ERROR, code)
        self.assertEqual([], calls)

    def test_tool_error_fails_even_with_label_or_on_push(self):
        for event, approved in (("pull_request", "false"), ("pull_request", "true"), ("push", "false")):
            with self.subTest(event=event, approved=approved):
                code, _, _ = self.run_gate(event, approved=approved, tool_error=102)
                self.assertEqual(TOOL_ERROR, code)

    def test_unreadable_base_fails_even_with_label_or_on_push(self):
        for event, approved in (("pull_request", "true"), ("push", "false")):
            with self.subTest(event=event, approved=approved):
                code, calls, _ = self.run_gate(event, base_ref="no-such-ref", approved=approved)
                self.assertEqual(TOOL_ERROR, code)
                self.assertEqual([], calls)


if __name__ == "__main__":
    unittest.main()
