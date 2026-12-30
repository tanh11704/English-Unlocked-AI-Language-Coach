import io
import json
import os
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import guard


class GuardTests(unittest.TestCase):
    def test_protected(self):
        for name in ["docs/adr/a.md", "tests/fsrs/vectors.json", ".env", "apps/web/.env.local",
                     "backend/../docs/adr/b", "../outside"]:
            with self.subTest(name=name), self.assertRaises(ValueError):
                guard.handle(dict(hook_event_name="PreToolUse", tool_input=dict(file_path=name)))

    def test_migrations(self):
        with patch.object(guard, "run", side_effect=[b"old.sql", b""]):
            self.assertTrue(guard.protected("backend/app/db/migration/V1.sql"))
            self.assertFalse(guard.protected("backend/app/db/migration/V2.sql"))

    @patch.object(guard, "run")
    def test_format(self, run):
        guard.handle(dict(hook_event_name="PostToolUse",
                          tool_input=dict(file_path="backend/modules/identity/src/A B.kt")))
        run.assert_called_once_with("mise", "exec", "--", "ktlint", "-F", "backend/modules/identity/src/A B.kt")

    @patch.object(guard, "run")
    def test_stop(self, run):
        with tempfile.TemporaryDirectory() as tmp:
            run.return_value = tmp.encode()
            name = "backend/modules/identity/X.kt"
            event = dict(session_id="abc", hook_event_name="Stop")
            with patch.object(guard, "snapshot", return_value={name: "old"}) as snap:
                guard.handle(dict(event, hook_event_name="SessionStart"))
                guard.handle(event)
                self.assertEqual(run.call_count, 2)
                snap.return_value = {name: "changed"}
                guard.handle(event)
                run.assert_called_with("mise", "exec", "--", "./gradlew", ":app:classes", ":modules:identity:classes")
                # A successful compile moves the baseline, so the next Stop does not compile again.
                guard.handle(event)
                guard.handle(dict(event, stop_hook_active=True))
                self.assertEqual(run.call_count, 5)

    def test_red_is_advisory_and_cached(self):
        with tempfile.TemporaryDirectory() as tmp:
            failure = subprocess.CalledProcessError(1, ["mise", "exec"])
            event = dict(session_id="abc", hook_event_name="Stop")
            with patch.object(guard, "snapshot", return_value={"backend/app/A.kt": "red"}), \
                    patch.object(guard, "run", side_effect=[tmp.encode(), failure, tmp.encode()]), \
                    patch("builtins.print") as output:
                self.assertEqual(0, guard.main(event))
                self.assertTrue(output.called)
                guard.handle(event)

    @patch("builtins.print")
    @patch.object(guard, "run", side_effect=FileNotFoundError("missing"))
    def test_missing_tool(self, run, output):
        for kind, code in [("PostToolUse", 0), ("Stop", 0), ("PreToolUse", 2)]:
            event = dict(hook_event_name=kind, tool_input={"file_path": "backend/app/db/migration/V1.sql"})
            self.assertEqual(guard.main(event), code)

    def test_snapshot_includes_new_content(self):
        with tempfile.TemporaryDirectory() as tmp:
            root = guard.Path(tmp).resolve()
            path = root / "backend/app/A.kt"
            path.parent.mkdir(parents=True)
            path.write_text("one")
            with patch.object(guard, "ROOT", root), patch.object(guard, "run", return_value=b"backend/app/A.kt\0backend/app/.env.yaml\0"):
                first = guard.snapshot()
                self.assertEqual(list(first), ["backend/app/A.kt"])
                path.write_text("two")
                self.assertNotEqual(first, guard.snapshot())

    def test_failure_tail_on_both_channels(self):
        failure = subprocess.CalledProcessError(1, ["gradlew"], output=b"start" + b"x"*2100 + b"\nEmailTest FAILED\xff")
        with patch.object(guard, "handle", side_effect=failure), patch("sys.stderr", new_callable=io.StringIO) as err, patch("sys.stdout", new_callable=io.StringIO) as out:
            self.assertEqual(0, guard.main({"hook_event_name": "Stop"}))
        message = json.loads(out.getvalue())["systemMessage"]
        self.assertIn("EmailTest FAILED", message)
        self.assertNotIn("start", message)
        self.assertEqual(err.getvalue().strip(), message)

    def test_session_cleanup(self):
        with tempfile.TemporaryDirectory() as tmp:
            directory = guard.Path(tmp)
            old = directory / ("claude-stop-" + "a"*64 + ".json")
            unrelated = directory / "claude-stop-other.json"
            for f in (old, unrelated):
                f.write_text("{}")
                os.utime(f, (1, 1))
            with patch.object(guard, "run", return_value=tmp.encode()), patch.object(guard, "snapshot", return_value={}):
                guard.handle(dict(hook_event_name="SessionStart", session_id="new"))
            self.assertFalse(old.exists())
            self.assertTrue(unrelated.exists())

    def test_scope(self):
        self.assertEqual([], guard.targets(["backend/AGENTS.md", "apps/web/src/app/page.tsx"]))
        self.assertEqual(["classes"], guard.targets(["settings.gradle.kts"]))
        self.assertIsNone(guard.project("backend/modules/evil;cmd/X.kt"))

    def test_scope_compiles_main_code_of_changed_projects(self):
        module = [":app:classes", ":modules:identity:classes"]
        for paths, expected in [
            (["backend/modules/identity/src/main/kotlin/A.kt"], module),
            (["backend/modules/identity/build.gradle.kts"], module),
            (["backend/app/src/main/kotlin/A.kt"], [":app:classes"]),
            (["backend/platform/src/main/kotlin/A.kt"], [":app:classes", ":platform:classes"]),
        ]:
            with self.subTest(paths=paths):
                self.assertEqual(expected, guard.targets(paths))

    def test_scope_ignores_test_sources_and_non_code(self):
        # Red tests often do not compile yet; Stop must not compile them.
        for path in ["backend/modules/identity/src/test/kotlin/ATest.kt",
                     "backend/app/src/test/kotlin/ArchitectureTest.kt",
                     "backend/modules/identity/src/main/resources/db/migration/identity/V2__x.sql",
                     "backend/app/src/main/resources/application.yaml"]:
            with self.subTest(path=path):
                self.assertEqual([], guard.targets([path]))

    def test_scope_compiles_every_project_for_shared_build_or_contract(self):
        for path in ["build.gradle.kts", "gradle.properties", "gradle/libs.versions.toml",
                     "build-logic/src/main/kotlin/eu.kotlin-conventions.gradle.kts", "api/API_SPEC.yaml"]:
            with self.subTest(path=path):
                self.assertEqual(["classes"], guard.targets([path, "backend/app/src/main/kotlin/A.kt"]))

    def test_project_ignores_removed_api_contract(self):
        self.assertIsNone(guard.project("backend/api-contract/build.gradle.kts"))

    @patch.object(guard, "run")
    def test_post_tool_use_skips_orval_generated_files(self, run):
        guard.handle(dict(hook_event_name="PostToolUse",
                          tool_input=dict(file_path="apps/web/src/api/generated/model/deck.ts")))
        run.assert_not_called()
        guard.handle(dict(hook_event_name="PostToolUse",
                          tool_input=dict(file_path="apps/web/src/api/client.ts")))
        run.assert_called_once_with(
            "mise", "exec", "--", "pnpm", "--dir", "apps/web", "exec", "eslint", "--fix", "src/api/client.ts"
        )

    @patch.object(guard, "run")
    def test_post_tool_use_runs_shellcheck_on_shell_scripts(self, run):
        guard.handle(dict(hook_event_name="PostToolUse",
                          tool_input=dict(file_path=".github/scripts/shell-lint.sh")))
        run.assert_called_once_with("mise", "exec", "--", "shellcheck", ".github/scripts/shell-lint.sh")

    def test_scope_ignores_static_api_docs_pages(self):
        self.assertEqual([], guard.targets(["api/docs/index.html"]))
        self.assertEqual(["classes"], guard.targets(["api/API_SPEC.yaml"]))


if __name__ == "__main__":
    unittest.main()
