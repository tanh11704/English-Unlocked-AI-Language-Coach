"""Checks the root Makefile provides unified automation targets via mise."""
import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MAKEFILE = ROOT / "Makefile"

REQUIRED_TARGETS = {
    "help",
    "gen",
    "gen-openapi",
    "gen-web",
    "gen-tokens",
    "gen-strings",
    "backend-run",
    "backend-build",
    "backend-test",
    "backend-lint",
    "backend-format",
    "web-install",
    "web-dev",
    "web-build",
    "web-test",
    "web-e2e",
    "web-lint",
    "ios-build",
    "ios-test",
    "ios-ci",
    "check-ci",
    "shell-lint",
    "verify",
    "infra-up",
    "infra-down",
}


class MakefileTest(unittest.TestCase):
    def test_makefile_exists(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")

    def test_declares_all_required_phony_targets(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        content = MAKEFILE.read_text()
        phony_targets = set()
        for line in content.splitlines():
            if line.startswith(".PHONY:"):
                phony_targets.update(line.split(":", 1)[1].split())
        missing = sorted(REQUIRED_TARGETS - phony_targets)
        self.assertEqual([], missing, f"Missing .PHONY targets: {missing}")
        for target in sorted(REQUIRED_TARGETS):
            self.assertRegex(content, rf"(?m)^{re.escape(target)}:")

    def test_wraps_gradlew_and_pnpm_with_mise(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        for lineno, line in enumerate(MAKEFILE.read_text().splitlines(), 1):
            if line.lstrip().startswith("#") or not line.startswith("\t"):
                continue
            for tool in ("./gradlew", "pnpm"):
                for match in re.finditer(rf"(?<![\w/]){re.escape(tool)}(?=\s|$)", line):
                    prefix = line[: match.start()]
                    self.assertTrue(
                        "mise exec -- " in prefix,
                        f"Line {lineno} runs {tool} without 'mise exec -- ': {line}",
                    )

    def test_make_help_dry_run_succeeds(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        result = subprocess.run(["make", "-n", "help"], cwd=ROOT, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, result.stderr or result.stdout)

    def test_verify_includes_shell_lint(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        match = re.search(r"(?m)^verify:([^\n#]*)", MAKEFILE.read_text())
        self.assertIsNotNone(match, "Missing verify target in Makefile")
        prereqs = match.group(1).split()
        self.assertIn("shell-lint", prereqs, f"verify prerequisites missing shell-lint: {prereqs}")

    def test_wraps_shell_lint_with_mise(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        content = MAKEFILE.read_text()
        for lineno, line in enumerate(content.splitlines(), 1):
            if line.lstrip().startswith("#") or not line.startswith("\t"):
                continue
            for tool in ("shell-lint.sh", "shellcheck"):
                for match in re.finditer(rf"(?<![\w.-]){re.escape(tool)}(?=\s|$)", line):
                    prefix = line[: match.start()]
                    self.assertIn(
                        "mise exec -- ",
                        prefix,
                        f"Line {lineno} runs {tool} without 'mise exec -- ': {line}",
                    )
        target_match = re.search(r"(?m)^shell-lint:[^\n]*\n((?:\t[^\n]*\n?)*)", content)
        self.assertIsNotNone(target_match, "Missing shell-lint target in Makefile")
        recipe = target_match.group(1)
        self.assertTrue(
            any(
                "mise exec -- " in line and ".github/scripts/shell-lint.sh" in line
                and line.index("mise exec -- ") < line.index(".github/scripts/shell-lint.sh")
                for line in recipe.splitlines()
                if line.startswith("\t") and not line.lstrip().startswith("#")
            ),
            f"shell-lint recipe must invoke .github/scripts/shell-lint.sh via 'mise exec -- ': {recipe!r}",
        )

    def test_gen_serializes_openapi_before_web_under_parallel_make(self):
        self.assertTrue(MAKEFILE.is_file(), "Root Makefile does not exist")
        with tempfile.TemporaryDirectory() as tmp:
            bin_dir = Path(tmp) / "bin"
            bin_dir.mkdir()
            log = Path(tmp) / "events.log"
            mise_stub = bin_dir / "mise"
            mise_stub.write_text(
                "#!/bin/sh\n"
                'case "$*" in\n'
                "  *generateOpenApiSpec*)\n"
                '    echo "start:gen-openapi" >> "$TEST_EVENT_LOG"\n'
                "    sleep 0.3\n"
                '    echo "end:gen-openapi" >> "$TEST_EVENT_LOG"\n'
                "    ;;\n"
                "  *gen:api*)\n"
                '    echo "start:gen-web" >> "$TEST_EVENT_LOG"\n'
                '    echo "end:gen-web" >> "$TEST_EVENT_LOG"\n'
                "    ;;\n"
                "esac\n"
                "exit 0\n"
            )
            mise_stub.chmod(0o755)
            python_stub = bin_dir / "python3"
            python_stub.write_text("#!/bin/sh\nexit 0\n")
            python_stub.chmod(0o755)
            env = dict(os.environ, PATH=f"{bin_dir}:{os.environ['PATH']}", TEST_EVENT_LOG=str(log))
            result = subprocess.run(["make", "-j4", "gen"], cwd=ROOT, env=env, capture_output=True, text=True)
            self.assertEqual(0, result.returncode, result.stdout + result.stderr)
            events = log.read_text().splitlines() if log.exists() else []
            self.assertIn("end:gen-openapi", events)
            self.assertIn("start:gen-web", events)
            self.assertLess(
                events.index("end:gen-openapi"),
                events.index("start:gen-web"),
                f"gen-openapi must finish before gen-web starts under make -j: {events}",
            )


if __name__ == "__main__":
    unittest.main()
