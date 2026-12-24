"""S1 (/verify EUALC-123 lần 3): kiểm bản Release không chứa auth giả của bản Debug.

Bản cũ dùng `strings | grep -q` cùng `set -o pipefail`: grep thoát sớm, strings nhận SIGPIPE, pipeline trả mã
khác 0 nên `if` hiểu là "không tìm thấy" đúng lúc chuỗi có mặt. Bản mới grep thẳng trên từng file Mach-O,
có đối chứng bắt buộc tìm thấy chuỗi đánh dấu trong bản Debug.
"""
import os
import re
import subprocess
import tempfile
import unittest
from pathlib import Path

from workflow import ROOT, SCRIPTS, WORKFLOWS

CHECK = SCRIPTS / "check-no-fake-auth.sh"
FAKE_AUTH = ROOT / "apps/ios/EnglishUnlocked/Features/Auth/Data/FakeAuthRepository.swift"
# Dài hơn 15 byte để Swift không lưu dạng small string nội tuyến mà nằm trong __cstring của binary.
MARKER = "EUALC123-DEBUG-FAKE-AUTH-MARKER"
MACHO_64 = b"\xcf\xfa\xed\xfe"
NOT_MACHO = b"<?xml version"


class FakeAuthCheckTest(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.TemporaryDirectory()
        self.root = Path(self.tmp.name)
        self.debug = self.app("Debug", {"EnglishUnlocked.debug.dylib": MACHO_64 + MARKER.encode()})
        self.release = self.app("Release", {"EnglishUnlocked": MACHO_64 + b"\0" * 64})

    def tearDown(self):
        self.tmp.cleanup()

    def app(self, name, files):
        app = self.root / name / "EnglishUnlocked.app"
        app.mkdir(parents=True)
        (app / "Info.plist").write_bytes(NOT_MACHO)
        for relative, content in files.items():
            path = app / relative
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_bytes(content)
        return app

    def run_check(self, debug=None, release=None, tmpdir=None):
        env = self.utf8_env()
        if tmpdir:
            # mktemp trên macOS bỏ qua TMPDIR, nên thay bằng bản giả luôn tạo file trong tmpdir.
            fake = Path(tmpdir) / "bin"
            fake.mkdir()
            (fake / "mktemp").write_text(f'#!/bin/sh\nexec /usr/bin/mktemp "{tmpdir}/made.XXXXXX"\n')
            (fake / "mktemp").chmod(0o755)
            env["PATH"] = f"{fake}:{env['PATH']}"
        return subprocess.run(
            ["bash", str(CHECK), str(debug or self.debug), str(release or self.release)],
            capture_output=True, text=True, env=env)

    @staticmethod
    def utf8_env():
        # Runner macOS chạy ở UTF-8: BSD grep ở locale này bỏ sót chuỗi sau byte nhị phân nếu script không ép C.
        env = {k: v for k, v in os.environ.items() if not k.startswith("LC_")}
        env["LANG"] = "en_US.UTF-8"
        return env

    def test_marked_debug_and_clean_release_passes(self):
        result = self.run_check()
        self.assertEqual(result.returncode, 0, result.stderr)

    def test_marker_in_large_release_binary_fails(self):
        # Chuỗi ở đầu file lớn: đúng ca SIGPIPE của bản cũ.
        (self.release / "EnglishUnlocked").write_bytes(MACHO_64 + MARKER.encode() + b"\0" * 8_000_000)
        result = self.run_check()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn(MARKER, result.stderr)

    def test_marker_in_any_release_macho_fails(self):
        framework = self.release / "Frameworks/Auth.framework/Auth"
        framework.parent.mkdir(parents=True)
        framework.write_bytes(MACHO_64 + b"x" + MARKER.encode())
        result = self.run_check()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Frameworks/Auth.framework/Auth", result.stderr)

    def test_other_fake_auth_strings_in_release_fail(self):
        for leaked in ("FakeAuthRepository", "mat-khau-dung"):
            with self.subTest(leaked=leaked):
                (self.release / "EnglishUnlocked").write_bytes(MACHO_64 + leaked.encode())
                self.assertNotEqual(self.run_check().returncode, 0)

    def test_control_fails_when_debug_lacks_marker(self):
        (self.debug / "EnglishUnlocked.debug.dylib").write_bytes(MACHO_64 + b"\0" * 64)
        result = self.run_check()
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("đối chứng", result.stderr)

    def test_missing_app_fails(self):
        for debug, release in ((self.root / "missing.app", None), (None, self.root / "missing.app")):
            with self.subTest(debug=debug, release=release):
                self.assertNotEqual(self.run_check(debug, release).returncode, 0)

    @unittest.skipIf(hasattr(os, "geteuid") and os.geteuid() == 0, "root đọc được mọi file")
    def test_leaves_no_temp_files_when_passing_or_failing(self):
        locked = self.release / "Frameworks/Locked.dylib"
        locked.parent.mkdir(parents=True)
        locked.write_bytes(MACHO_64)
        cases = {"đạt": None, "fail giữa lúc quét": 0}
        for label, mode in cases.items():
            with self.subTest(label), tempfile.TemporaryDirectory() as tmpdir:
                locked.chmod(0o644 if mode is None else mode)
                try:
                    result = self.run_check(tmpdir=tmpdir)
                finally:
                    locked.chmod(0o644)
                self.assertEqual(result.returncode == 0, mode is None, result.stderr)
                self.assertEqual(sorted(os.listdir(tmpdir)), ["bin"], "file tạm của mktemp chưa bị xóa")

    def test_release_without_macho_fails(self):
        (self.release / "EnglishUnlocked").write_bytes(NOT_MACHO)
        self.assertNotEqual(self.run_check().returncode, 0)

    @unittest.skipIf(hasattr(os, "geteuid") and os.geteuid() == 0, "root đọc được mọi file")
    def test_unreadable_release_file_fails(self):
        # Không đọc được file thì không biết nó có chứa auth giả hay không: phải fail, không được bỏ qua.
        locked = self.release / "Frameworks/Locked.dylib"
        locked.parent.mkdir(parents=True)
        locked.write_bytes(MACHO_64 + MARKER.encode())
        os.chmod(locked, 0)
        try:
            result = self.run_check()
        finally:
            os.chmod(locked, 0o644)
        self.assertNotEqual(result.returncode, 0)
        self.assertIn("Locked.dylib", result.stderr)


class FakeAuthMarkerSourceTest(unittest.TestCase):
    def test_marker_is_debug_only_long_and_used(self):
        self.assertGreater(len(MARKER.encode()), 15)
        text = FAKE_AUTH.read_text()
        self.assertTrue(text.lstrip().startswith("#if DEBUG"))
        self.assertTrue(text.rstrip().endswith("#endif"))
        self.assertEqual(text.count(f'"{MARKER}"'), 1, "khai báo chuỗi đánh dấu đúng một lần")
        name = re.search(rf'static let (\w+) = "{MARKER}"', text)
        self.assertIsNotNone(name, "chuỗi đánh dấu phải là static let")
        uses = re.findall(rf"\b{name.group(1)}\b", text)
        self.assertGreaterEqual(len(uses), 2, "chuỗi đánh dấu phải được dùng khi cấp token giả")

    def test_check_script_uses_same_marker(self):
        self.assertIn(MARKER, CHECK.read_text())


class NoPipelineGrepTest(unittest.TestCase):
    PIPE_GREP_Q = re.compile(r"\|\s*grep\b[^\n|]*\s-(?:[A-Za-z]*q[A-Za-z]*|-quiet)\b")

    def test_ci_scripts_and_workflows_do_not_pipe_into_grep_q(self):
        files = sorted(SCRIPTS.glob("*.sh")) + sorted(WORKFLOWS.glob("*.yml"))
        offenders = [
            f"{path.relative_to(ROOT)}:{number}"
            for path in files
            for number, line in enumerate(path.read_text().splitlines(), 1)
            if self.PIPE_GREP_Q.search(line)
        ]
        self.assertEqual(offenders, [])

    def test_pattern_catches_quiet_flag_in_any_form(self):
        caught = [
            "strings a | grep -q x", "redis-cli ping | grep -qx PONG", "strings a | grep -qE 'x|y'",
            "strings a | grep -Eq x", "strings a | grep -aqF x", "strings a | grep --quiet x",
            "strings a | grep -i -q x",
        ]
        ignored = ["grep -aqF -- x file", "strings a | grep x", "strings a | grep -c x", "echo 'equal' | grep -v x"]
        for line in caught:
            with self.subTest(line=line):
                self.assertRegex(line, self.PIPE_GREP_Q)
        for line in ignored:
            with self.subTest(line=line):
                self.assertNotRegex(line, self.PIPE_GREP_Q)

    def test_ios_ci_runs_check_on_debug_and_release_apps(self):
        text = (SCRIPTS / "ios-ci.sh").read_text()
        self.assertIn("check-no-fake-auth.sh", text)
        self.assertIn("Debug-iphonesimulator/EnglishUnlocked.app", text)
        self.assertIn("Release-iphonesimulator/EnglishUnlocked.app", text)

    def test_release_is_stripped_like_shipped_build(self):
        # Binary chưa strip giữ bảng debug symbol (tên file FakeAuthRepository.swift, đường dẫn máy build) dù code
        # đã bị #if DEBUG loại. Kiểm trên binary đã strip như bản archive thật.
        text = (SCRIPTS / "ios-ci.sh").read_text()
        release = text[text.index("-configuration Release"):text.index("check-no-fake-auth.sh")]
        self.assertIn("DEPLOYMENT_POSTPROCESSING=YES", release)
        self.assertIn("STRIP_INSTALLED_PRODUCT=YES", release)


if __name__ == "__main__":
    unittest.main()
