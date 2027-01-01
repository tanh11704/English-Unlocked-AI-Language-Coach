import json
import os
import plistlib
import re
import subprocess
import sys
import tempfile
import unittest
from pathlib import Path

from workflow import ROOT, SCRIPTS, load_workflow, steps_of

PINNED = re.compile(r"^[\w.-]+/[\w./-]+@[0-9a-f]{40}$")


class IosCiTest(unittest.TestCase):
    def setUp(self):
        self.workflow = load_workflow("ios.yml")
        self.assertTrue(self.workflow, "Chưa có .github/workflows/ios.yml")
        self.steps = steps_of(self.workflow)
        self.commands = [step.get("run", "") for step in self.steps]

    def test_runs_on_ios_related_changes_only(self):
        events = self.workflow["on"]
        self.assertIn("main", events["push"]["branches"])
        for event in ("push", "pull_request"):
            paths = events[event]["paths"]
            for path in ("apps/ios/**", "api/API_SPEC.yaml", "packages/design-tokens/**",
                         ".github/workflows/ios.yml", ".github/scripts/ios-ci.sh",
                         ".github/scripts/select_xcode.py", ".github/scripts/check-no-fake-auth.sh",
                         ".github/scripts/select_simulator.py"):
                self.assertIn(path, paths, f"{event} thiếu {path}")

    def test_runs_when_web_sources_of_ios_strings_change(self):
        for event in ("push", "pull_request"):
            paths = self.workflow["on"][event]["paths"]
            for path in ("apps/web/messages/**", "apps/web/src/content/personalityPreview.json"):
                self.assertIn(path, paths, f"{event} thiếu {path}")

    def test_macos_job_with_timeout_and_read_only_token(self):
        self.assertEqual(self.workflow.get("permissions"), {"contents": "read"})
        for job in self.workflow["jobs"].values():
            # Image Xcode 27 chính thức của GitHub (arm64); project.xcproj cần Xcode 27.
            self.assertEqual(job["runs-on"], "xcode-27")
            self.assertLessEqual(job["timeout-minutes"], 30)

    def test_prints_selected_xcode_version_before_build(self):
        names = [step.get("name", "") for step in self.steps]
        index = next(i for i, step in enumerate(self.steps) if ".github/scripts/ios-ci.sh" in step.get("run", ""))
        before = " ".join(step.get("run", "") for step in self.steps[:index])
        self.assertIn("select_xcode.py", before)
        self.assertIn("xcodebuild -version", before)
        self.assertNotIn("continue-on-error", str(self.workflow))

    def test_actions_are_pinned_by_sha(self):
        for step in self.steps:
            if "uses" in step:
                self.assertRegex(step["uses"], PINNED)

    def test_checks_generated_tokens_and_strings(self):
        self.assertTrue(any("node --test packages/design-tokens/build-swift.test.mjs" in c for c in self.commands))
        self.assertTrue(any("python3 apps/ios/scripts/strings.py --check" in c for c in self.commands))

    def test_runs_xcode_tests_and_release_check_via_script(self):
        self.assertTrue(any(".github/scripts/ios-ci.sh" in c for c in self.commands))
        script = SCRIPTS / "ios-ci.sh"
        self.assertTrue(script.is_file(), "Chưa có .github/scripts/ios-ci.sh")
        self.assertTrue(os.access(script, os.X_OK), "ios-ci.sh phải có quyền chạy")
        text = script.read_text()
        self.assertIn("set -euo pipefail", text)
        self.assertIn("xcodebuild test", text)
        self.assertIn("-configuration Release", text)
        # Bản Release không được chứa auth giả của bản Debug (kiểm trong check-no-fake-auth.sh).
        self.assertIn("check-no-fake-auth.sh", text)
        check = (SCRIPTS / "check-no-fake-auth.sh").read_text()
        self.assertIn("an@example.com", check)
        self.assertIn("FakeAuthRepository", check)


    def test_script_selects_newest_xcode_and_requires_xcode_27(self):
        text = (SCRIPTS / "ios-ci.sh").read_text()
        # Runner có nhiều Xcode; project.xcproj dùng định dạng của Xcode 27.
        self.assertIn("select_xcode.py", text)
        self.assertNotIn("sort -V", text)
        self.assertIn("DEVELOPER_DIR", text)
        self.assertRegex(text, r"MIN_XCODE_MAJOR=27")
        # Chọn simulator theo phiên bản runtime dạng số, không theo thứ tự chuỗi.
        self.assertNotIn("sorted((runtime for runtime in devices", text)

class SelectXcodeTest(unittest.TestCase):
    """Runner có thể cài cả bản beta/RC; script phải chọn bản ổn định mới nhất theo phiên bản thật."""

    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.apps = Path(self.tmp.name)

    def tearDown(self):
        self.tmp.cleanup()

    def add(self, name, version, build=None):
        contents = self.apps / name / "Contents"
        (contents / "Developer").mkdir(parents=True)
        with open(contents / "Info.plist", "wb") as f:
            plistlib.dump({"CFBundleShortVersionString": version}, f)
        if build:
            with open(contents / "version.plist", "wb") as f:
                plistlib.dump({"ProductBuildVersion": build}, f)

    def select(self):
        result = subprocess.run(
            [sys.executable, str(SCRIPTS / "select_xcode.py"), str(self.apps)],
            capture_output=True, text=True)
        return result.returncode, result.stdout.strip()

    def test_prefers_newest_stable_over_beta_and_rc(self):
        self.add("Xcode_26.4.app", "26.4")
        self.add("Xcode_27.0.app", "27.0")
        self.add("Xcode_27.1_beta_3.app", "27.1")
        self.add("Xcode_27.1_Release_Candidate.app", "27.1")
        code, out = self.select()
        self.assertEqual(code, 0)
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_compares_versions_numerically_from_info_plist(self):
        self.add("Xcode_27.9.app", "27.9")
        self.add("Xcode_27.10.app", "27.10")
        self.add("Xcode.app", "26.2")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.10.app/Contents/Developer"))

    def test_symlink_to_beta_is_skipped(self):
        self.add("Xcode_27.1_beta.app", "27.1")
        self.add("Xcode_26.4.app", "26.4")
        (self.apps / "Xcode.app").symlink_to(self.apps / "Xcode_27.1_beta.app")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_26.4.app/Contents/Developer"))

    def test_stable_build_ending_in_lowercase_is_selected(self):
        # Bản chính thức cũng có thể có build kết thúc bằng chữ thường (Xcode 15.0 là 15A240d), nên không dựa vào số build.
        self.add("Xcode_27.0.app", "27.0", build="27A266a")
        self.add("Xcode_26.4.app", "26.4", build="26E100")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_beta_in_name_is_skipped_case_insensitively(self):
        self.add("Xcode-BETA.app", "27.2", build="27C47")
        self.add("Xcode_27.1_Beta_2.app", "27.1")
        self.add("Xcode_27.0.app", "27.0")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_plain_named_symlink_to_beta_is_skipped(self):
        self.add("Xcode_27.2_Beta.app", "27.2", build="27C47")
        self.add("Xcode_27.0.app", "27.0")
        (self.apps / "Xcode.app").symlink_to(self.apps / "Xcode_27.2_Beta.app")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_release_candidate_with_hyphen_is_skipped(self):
        # Nit 1 /verify EUALC-123 lần 5.
        self.add("Xcode_27.1_Release-Candidate.app", "27.1")
        self.add("Xcode_27.0.app", "27.0")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_symlink_into_beta_folder_is_skipped(self):
        # Nit 1 /verify EUALC-123 lần 5: tên app bình thường nhưng nằm trong thư mục beta.
        beta_dir = self.apps / "Beta"
        contents = beta_dir / "Xcode.app/Contents"
        (contents / "Developer").mkdir(parents=True)
        with open(contents / "Info.plist", "wb") as f:
            plistlib.dump({"CFBundleShortVersionString": "27.2"}, f)
        self.add("Xcode_27.0.app", "27.0")
        (self.apps / "Xcode-latest.app").symlink_to(beta_dir / "Xcode.app")
        _, out = self.select()
        self.assertEqual(out, str(self.apps / "Xcode_27.0.app/Contents/Developer"))

    def test_no_stable_xcode_prints_nothing(self):
        self.add("Xcode_27.1_beta.app", "27.1")
        code, out = self.select()
        self.assertEqual((code, out), (0, ""))


class SelectSimulatorTest(unittest.TestCase):
    """Nit /verify EUALC-123 lần 4: không chọn runtime mới hơn SDK của Xcode (thường là runtime beta cài thêm),
    và báo rõ khi không có simulator iPhone thay vì traceback StopIteration."""

    @staticmethod
    def runtime(version, suffix=""):
        ident = "com.apple.CoreSimulator.SimRuntime.iOS-" + version.replace(".", "-") + suffix
        return {"identifier": ident, "version": version, "platform": "iOS", "isAvailable": True}

    def select(self, runtimes, devices, sdk="27.3"):
        data = {"runtimes": runtimes, "devices": devices}
        return subprocess.run(
            [sys.executable, str(SCRIPTS / "select_simulator.py"), sdk],
            input=json.dumps(data), capture_output=True, text=True)

    @staticmethod
    def phone(udid, name="iPhone 18 Pro"):
        return {"udid": udid, "name": name, "isAvailable": True}

    def test_skips_runtime_newer_than_sdk(self):
        old, beta = self.runtime("27.2"), self.runtime("27.4")
        result = self.select([old, beta], {
            old["identifier"]: [self.phone("STABLE")],
            beta["identifier"]: [self.phone("BETA")],
        })
        self.assertEqual((result.returncode, result.stdout.strip()), (0, "STABLE"), result.stderr)

    def test_picks_newest_runtime_not_newer_than_sdk(self):
        a, b = self.runtime("27.0"), self.runtime("27.3")
        result = self.select([a, b], {a["identifier"]: [self.phone("A")], b["identifier"]: [self.phone("B")]})
        self.assertEqual(result.stdout.strip(), "B")

    def test_no_iphone_reports_clearly(self):
        rt = self.runtime("27.2")
        result = self.select([rt], {rt["identifier"]: [self.phone("PAD", name="iPad Pro")]})
        self.assertEqual(result.returncode, 1)
        self.assertNotIn("Traceback", result.stderr)
        self.assertIn("Không có simulator iPhone", result.stderr)
        self.assertIn("27.3", result.stderr)


class WorkflowXcodeStepTest(unittest.TestCase):
    """Bước in Xcode trên runner: không có bản ổn định thì dừng với ::error::, lệch bản tham chiếu chỉ cảnh báo."""

    def run_step(self, selected, version_output):
        steps = steps_of(load_workflow("ios.yml"))
        step = next(s for s in steps if "select_xcode.py" in s.get("run", ""))
        with tempfile.TemporaryDirectory() as tmp:
            bin_dir = Path(tmp)
            calls = bin_dir / "xcodebuild-calls"
            fakes = {
                "python3": f"#!/bin/sh\nprintf '%s' '{selected}'\n",
                "xcodebuild": f"#!/bin/sh\necho called >> '{calls}'\nprintf '%b\\n' '{version_output}'\n",
                "xcrun": "#!/bin/sh\necho '== Runtimes =='\n",
            }
            for name, body in fakes.items():
                (bin_dir / name).write_text(body)
                (bin_dir / name).chmod(0o755)
            env = dict(os.environ, PATH=f"{bin_dir}:{os.environ['PATH']}", **step.get("env", {}))
            result = subprocess.run(
                ["bash", "--noprofile", "--norc", "-eo", "pipefail", "-c", step["run"]],
                cwd=ROOT, capture_output=True, text=True, env=env)
            called = calls.exists()
        return result, called

    def test_step_runs_with_bash_like_this_test(self):
        # Nit 2 /verify EUALC-123 lần 5: test chạy bước bằng bash -eo pipefail, workflow phải dùng cùng shell.
        steps = steps_of(load_workflow("ios.yml"))
        step = next(s for s in steps if "select_xcode.py" in s.get("run", ""))
        self.assertEqual(step.get("shell"), "bash")

    def test_no_stable_xcode_fails_with_error_annotation(self):
        result, called = self.run_step("", "Xcode 27.3\\nBuild version 27C47")
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("::error::", result.stdout)
        self.assertFalse(called, "Không được chạy xcodebuild với DEVELOPER_DIR rỗng")

    def test_reference_version_passes_without_warning(self):
        result, _ = self.run_step("/Applications/Xcode.app/Contents/Developer", "Xcode 27.3\\nBuild version 27C47")
        self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
        self.assertNotIn("::warning::", result.stdout)

    def test_other_version_only_warns(self):
        for output in ("Xcode 27.4\\nBuild version 27D12", "Xcode 27.3\\nBuild version 27C50"):
            with self.subTest(output=output):
                result, _ = self.run_step("/Applications/Xcode.app/Contents/Developer", output)
                self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
                self.assertIn("::warning::", result.stdout)
                self.assertIn("27.3", result.stdout)


class IosCiXcodeMissingTest(unittest.TestCase):
    """N5: không chạy được xcodebuild (CommandLineTools, DEVELOPER_DIR sai) thì báo rõ thay vì dừng im lặng."""

    def test_reports_clearly_when_xcodebuild_fails(self):
        with tempfile.TemporaryDirectory() as tmp:
            fake = Path(tmp) / "xcodebuild"
            fake.write_text("#!/bin/sh\necho 'xcode-select: error: tool requires Xcode' >&2\nexit 1\n")
            fake.chmod(0o755)
            env = dict(os.environ, PATH=f"{tmp}:{os.environ['PATH']}", DEVELOPER_DIR=tmp)
            result = subprocess.run(["bash", str(SCRIPTS / "ios-ci.sh")], capture_output=True, text=True, env=env)
        self.assertEqual(result.returncode, 1)
        self.assertIn("Không chạy được xcodebuild", result.stderr)
        self.assertIn("select_xcode.py", result.stderr)


if __name__ == "__main__":
    unittest.main()
