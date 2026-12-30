"""Claude Code hooks. Run from the repository, never interpolate tool input into shell."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys
import time

ROOT = Path(__file__).resolve().parents[2]


def run(*args):
    return subprocess.check_output(args, cwd=ROOT, stderr=subprocess.STDOUT)


def protected(path):
    parts = Path(path).parts
    if any(p.lower().startswith(".env") for p in parts):
        return True
    key = path.lower()
    if key.startswith("docs/adr/") or key == "tests/fsrs/vectors.json":
        return True
    if "/db/migration/" in "/" + key:
        # HEAD also covers a migration removed from the staging area.
        return bool(run("git", "--literal-pathspecs", "ls-tree", "-r", "--name-only",
                        "HEAD", "--", path))
    return False


def project(path):
    match = re.match(r"backend/(modules/[a-z][a-z0-9-]*|app|platform)/", path)
    return ":" + match[1].replace("/", ":") if match else None


def targets(paths):
    tasks = set()
    for path in paths:
        if path.startswith(("build-logic/", "gradle/")) or path in (
                "settings.gradle.kts", "build.gradle.kts", "gradle.properties", "api/API_SPEC.yaml"):
            return ["classes"]
        # Red tests often do not compile yet, so Stop only compiles main code.
        if not path.endswith((".kt", ".kts", ".java")) or "/src/test/" in path:
            continue
        target = project(path)
        if target:
            tasks.update([target + ":classes", ":app:classes"])
    return sorted(tasks)


def snapshot():
    paths = set()
    for args in [("diff", "--no-renames", "--name-only", "-z", "HEAD", "--"),
                 ("ls-files", "-z", "--others", "--exclude-standard")]:
        paths.update(os.fsdecode(run("git", *args)).split("\0"))
    state = {}
    for name in paths:
        if not targets([name]) or any(part.lower().startswith(".env") for part in Path(name).parts):
            continue
        path = ROOT / name
        if path.resolve() != path or not path.is_file():
            state[name] = None
        else:
            state[name] = hashlib.sha256(path.read_bytes()).hexdigest()
    return state


def check_changes(event):
    if event.get("stop_hook_active"):
        return
    git_dir = Path(os.fsdecode(run("git", "rev-parse", "--absolute-git-dir")).strip())
    session = hashlib.sha256(event["session_id"].encode()).hexdigest()
    cache = git_dir / ("claude-stop-" + session + ".json")
    current = snapshot()
    previous = json.loads(cache.read_text()) if cache.exists() else {}
    if event["hook_event_name"] == "SessionStart":
        if not cache.exists():
            cache.write_text(json.dumps(current))
        cutoff = time.time() - 30 * 86400
        for entry in git_dir.glob("claude-stop-*.json"):
            if entry != cache and re.fullmatch(r"claude-stop-[0-9a-f]{64}\.json", entry.name):
                if entry.is_file() and not entry.is_symlink() and entry.stat().st_mtime < cutoff:
                    entry.unlink(missing_ok=True)
        return
    changed = {p for p in current if p not in previous or current[p] != previous[p]}
    # A reverted file can also affect another changed file in the same module.
    changed.update(previous.keys() - current.keys())
    tasks = targets(changed)
    if not tasks:
        return
    try:
        run("mise", "exec", "--", "./gradlew", *tasks)
    except subprocess.CalledProcessError:
        # A red TDD result must not restart the agent or rerun on a question.
        cache.write_text(json.dumps(current))
        raise
    cache.write_text(json.dumps(current))


def handle(event):
    kind = event["hook_event_name"]
    if kind in ("SessionStart", "Stop"):
        check_changes(event)
        return

    data = event["tool_input"]
    raw = data.get("file_path") or data.get("notebook_path")
    if not raw:
        raise ValueError("Missing path")
    path = Path(event.get("cwd", ROOT)) / raw
    relative = path.resolve().relative_to(ROOT).as_posix()
    lexical = Path(os.path.abspath(path)).relative_to(ROOT).as_posix()
    if protected(lexical) or protected(relative):
        raise ValueError("Protected path")
    if kind == "PostToolUse":
        target = project(relative)
        if target and relative.endswith(".kt"):
            run("mise", "exec", "--", "ktlint", "-F", relative)
        elif (relative.startswith("apps/web/src/")
              and not relative.startswith("apps/web/src/api/generated/")
              and relative.endswith((".ts", ".tsx"))):
            run("mise", "exec", "--", "pnpm", "--dir", "apps/web", "exec",
                "eslint", "--fix", relative[len("apps/web/"):])
        elif relative.startswith("apps/ios/") and relative.endswith(".swift"):
            run("xcrun", "swift-format", "format", "--in-place", relative)
        elif relative.endswith(".sh"):
            run("mise", "exec", "--", "shellcheck", relative)


def main(event):
    try:
        handle(event)
    except (OSError, ValueError, KeyError, RuntimeError, subprocess.CalledProcessError) as error:
        if event.get("hook_event_name") not in ("PostToolUse", "Stop", "SessionStart"):
            print("Hook blocked:", error, file=sys.stderr)
            return 2
        message = f"{event['hook_event_name']}: {error} Kiểm tra lại bằng /verify."
        if isinstance(error, subprocess.CalledProcessError) and error.output:
            output = error.output
            if isinstance(output, bytes):
                output = output.decode("utf-8", errors="replace")
            message += "\n" + output.rstrip()[-2000:]
        print(message, file=sys.stderr)
        print(json.dumps({"systemMessage": message}))
    return 0


if __name__ == "__main__":
    try:
        payload = json.load(sys.stdin)
    except ValueError:
        sys.exit(2)
    sys.exit(main(payload))
