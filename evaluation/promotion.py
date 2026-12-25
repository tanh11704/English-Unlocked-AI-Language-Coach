"""Bind a promotion to a reviewed full evaluation from the PR base."""
import hashlib
import json
import os
import re
import subprocess
from decimal import Decimal


def registry(text):
    versions = {}
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith(("#", "!")):
            continue
        match = re.fullmatch(r"(legacy/)?([\w-][\w.-]*)\s*=\s*(\w+)", line, re.ASCII)
        if not match:
            raise ValueError("invalid registry")
        legacy, version, status = match.groups()
        if not legacy:
            if version in versions or status not in {"ACTIVE", "CANARY", "DRAFT", "RETIRED"}:
                raise ValueError("invalid registry status")
            versions[version] = status
    return versions


def fingerprint(root, agent, versions, text):
    digest = hashlib.sha256()
    for version in versions:
        ref = f"{agent}/{version}"
        legacy = re.search(rf"^legacy/{re.escape(version)}\s*=\s*true\s*$", text, re.M)
        digest.update(f"{ref}:{bool(legacy)}".encode())
        for path in (root / "prompts" / ref / "prompt.md",
                     root / "prompts" / ref / "schema.json",
                     root / "evaluation" / ref / "cases.jsonl"):
            digest.update(hashlib.sha256(path.read_bytes()).digest())
        extra = root / "evaluation" / ref / "injection.jsonl"
        # Bind both presence and contents to this version, including removal.
        digest.update(b"injection:present" if extra.is_file() else b"injection:absent")
        if extra.is_file():
            digest.update(hashlib.sha256(extra.read_bytes()).digest())
    return digest.hexdigest()


def base_file(root, revision, path):
    if not re.fullmatch("[0-9a-f]{40}", revision):
        raise ValueError("invalid promotion base")
    files = subprocess.check_output(["git", "ls-tree", "--name-only", revision, "--", path],
                                    cwd=root, text=True)
    if not files.strip():
        return None
    return subprocess.check_output(["git", "show", f"{revision}:{path}"], cwd=root, text=True)


def select_pair(root, agent, text, check_promotion):
    versions = registry(text)
    active = [v for v, status in versions.items() if status == "ACTIVE"]
    canary = [v for v, status in versions.items() if status == "CANARY"]
    if len(active) != 1 or len(canary) > 1:
        raise ValueError("promotion requires one ACTIVE and at most one CANARY")
    current = active[0]
    revision = os.getenv("AI_EVAL_BASE_SHA")
    previous = root / "base-registry.properties"
    if revision:
        old = base_file(root, revision, f"prompts/{agent}/registry.properties") or ""
    elif os.getenv("AI_EVAL_ROOT") and previous.is_file():
        old = previous.read_text()
    else:
        old = text
    base = registry(old)
    if base.get(current) != "ACTIVE":
        prior = [v for v in base if base[v] == "ACTIVE"]
        if not revision or len(prior) != 1 or base.get(current) != "CANARY":
            raise ValueError("promotion missing baseline or reviewed evidence")
        evidence = base_file(root, revision, f"evaluation/{agent}/{current}/evidence.json")
        if not evidence:
            raise ValueError("promotion missing reviewed evidence")
        report = json.loads(evidence, parse_float=Decimal, parse_int=Decimal)
        expected = fingerprint(root, agent, (prior[0], current), text)
        if report.get("fingerprint") != expected or report.get("source") != "live-full":
            raise ValueError("promotion evidence mismatch")
        check_promotion(report)
    return current, canary[0] if canary else current
