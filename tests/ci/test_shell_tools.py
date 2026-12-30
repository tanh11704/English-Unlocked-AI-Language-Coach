"""Checks pinned shellcheck and jq tooling across mise, Makefile helpers, and Backend CI."""
from __future__ import annotations

import os
import re
import shutil
import subprocess
import tempfile
import unittest

from workflow import ROOT, SCRIPTS, load_workflow, step_index, steps_of


def pinned_mise_tool(name: str) -> str | None:
    mise = (ROOT / "mise.toml").read_text()
    match = re.search(rf'^{re.escape(name)}\s*=\s*"([^"]+)"', mise, re.MULTILINE)
    return match.group(1) if match else None


def tool_cmd(*args: str) -> list[str]:
    if not os.environ.get("GITHUB_ACTIONS") and shutil.which("mise"):
        return ["mise", "exec", "--", *args]
    return list(args)


class MiseShellToolsTest(unittest.TestCase):
    def test_mise_pins_shellcheck_and_jq(self):
        self.assertEqual("0.12.0", pinned_mise_tool("shellcheck"))
        self.assertEqual("1.8.2", pinned_mise_tool("jq"))

    def test_shellcheckrc_exists_with_source_settings(self):
        rc = ROOT / ".shellcheckrc"
        self.assertTrue(rc.is_file(), ".shellcheckrc does not exist at repo root")
        text = rc.read_text()
        self.assertIn("external-sources=true", text)
        self.assertIn("source-path=SCRIPTDIR", text)
        for lineno, line in enumerate(text.splitlines(), 1):
            stripped = line.strip()
            if not stripped or stripped.startswith("#"):
                continue
            self.assertNotIn("disable=", stripped, f".shellcheckrc line {lineno} globally disables checks: {line}")

    def test_pinned_shellcheck_and_jq_are_runnable_with_matching_versions(self):
        sc_ver = pinned_mise_tool("shellcheck")
        jq_ver = pinned_mise_tool("jq")
        self.assertIsNotNone(sc_ver, "shellcheck is not pinned in mise.toml")
        self.assertIsNotNone(jq_ver, "jq is not pinned in mise.toml")

        sc = subprocess.run(tool_cmd("shellcheck", "--version"), cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(0, sc.returncode, sc.stdout + sc.stderr)
        self.assertIn(f"version: {sc_ver}", sc.stdout)

        jq = subprocess.run(tool_cmd("jq", "--version"), cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(0, jq.returncode, jq.stdout + jq.stderr)
        self.assertIn(f"jq-{jq_ver}", jq.stdout)

        jq_filter = subprocess.run(
            tool_cmd("jq", "-r", ".ok"),
            input='{"ok":"yes"}\n',
            cwd=ROOT,
            capture_output=True,
            text=True,
        )
        self.assertEqual(0, jq_filter.returncode, jq_filter.stdout + jq_filter.stderr)
        self.assertEqual("yes", jq_filter.stdout.strip())


class ShellLintScriptTest(unittest.TestCase):
    LINT_SCRIPT = SCRIPTS / "shell-lint.sh"

    def test_shell_lint_script_exists_and_is_executable(self):
        self.assertTrue(self.LINT_SCRIPT.is_file(), ".github/scripts/shell-lint.sh is missing")
        self.assertTrue(os.access(self.LINT_SCRIPT, os.X_OK), ".github/scripts/shell-lint.sh must be executable")

    def test_shell_lint_enforces_clean_scripts_rejects_bad_and_empty_dirs(self):
        self.assertTrue(self.LINT_SCRIPT.is_file(), ".github/scripts/shell-lint.sh is missing")
        with tempfile.TemporaryDirectory() as tmp:
            empty_dir = os.path.join(tmp, "empty")
            clean_dir = os.path.join(tmp, "clean")
            bad_dir = os.path.join(tmp, "bad")
            for directory in (empty_dir, clean_dir, bad_dir):
                os.mkdir(directory)

            with open(os.path.join(clean_dir, "good.sh"), "w", encoding="utf-8") as fh:
                fh.write('#!/usr/bin/env bash\nset -euo pipefail\nmsg="ok"\necho "$msg"\n')
            with open(os.path.join(bad_dir, "broken.sh"), "w", encoding="utf-8") as fh:
                fh.write('#!/usr/bin/env bash\nset -euo pipefail\nexport VALUE="$(echo hi)"\necho $VALUE\n')

            empty_res = subprocess.run(
                tool_cmd(str(self.LINT_SCRIPT), empty_dir), cwd=ROOT, capture_output=True, text=True
            )
            self.assertNotEqual(0, empty_res.returncode, "empty directory must fail")

            clean_res = subprocess.run(
                tool_cmd(str(self.LINT_SCRIPT), clean_dir), cwd=ROOT, capture_output=True, text=True
            )
            self.assertEqual(0, clean_res.returncode, clean_res.stdout + clean_res.stderr)

            bad_res = subprocess.run(
                tool_cmd(str(self.LINT_SCRIPT), bad_dir), cwd=ROOT, capture_output=True, text=True
            )
            output = bad_res.stdout + bad_res.stderr
            self.assertNotEqual(0, bad_res.returncode, "script with SC2155/SC2086 must fail")
            self.assertTrue("SC2155" in output or "SC2086" in output, output)

    def test_all_repo_shell_scripts_pass_shellcheck(self):
        self.assertTrue(self.LINT_SCRIPT.is_file(), ".github/scripts/shell-lint.sh is missing")
        result = subprocess.run(tool_cmd(str(self.LINT_SCRIPT)), cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stdout + result.stderr)


class CiShellToolsTest(unittest.TestCase):
    def test_ci_installs_pinned_shellcheck_and_jq_matching_mise_with_sha256(self):
        sc_ver = pinned_mise_tool("shellcheck")
        jq_ver = pinned_mise_tool("jq")
        self.assertIsNotNone(sc_ver, "shellcheck is not pinned in mise.toml")
        self.assertIsNotNone(jq_ver, "jq is not pinned in mise.toml")

        steps = steps_of(load_workflow("ci.yml"))
        install_idx = step_index(
            steps, lambda s: f"shellcheck-v{sc_ver}.linux.x86_64.tar.xz" in s.get("run", "")
        )
        self.assertGreaterEqual(install_idx, 0, f"ci.yml does not install shellcheck {sc_ver}")
        run_block = steps[install_idx]["run"]
        self.assertIn(f"jq-{jq_ver}/jq-linux-amd64", run_block)
        self.assertIn("sha256sum -c", run_block)
        self.assertIn("GITHUB_PATH", run_block)

        check_ci_idx = step_index(steps, lambda s: "unittest discover -s tests/ci" in s.get("run", ""))
        self.assertGreaterEqual(check_ci_idx, 0)
        self.assertLess(install_idx, check_ci_idx, "shell tools must be installed before Check CI configuration")

    def test_ci_runs_shell_lint_before_gradle_build(self):
        steps = steps_of(load_workflow("ci.yml"))
        lint_steps = [s for s in steps if ".github/scripts/shell-lint.sh" in s.get("run", "")]
        self.assertEqual(1, len(lint_steps), "ci.yml must run .github/scripts/shell-lint.sh exactly once")
        lint_step = lint_steps[0]
        self.assertFalse(lint_step.get("continue-on-error", False))
        self.assertNotIn("if", lint_step)

        lint_idx = step_index(steps, lambda s: ".github/scripts/shell-lint.sh" in s.get("run", ""))
        build_idx = step_index(steps, lambda s: s.get("run", "").strip() == "./gradlew build")
        self.assertGreaterEqual(build_idx, 0)
        self.assertLess(lint_idx, build_idx, "shell-lint must fail fast before ./gradlew build")


if __name__ == "__main__":
    unittest.main()
