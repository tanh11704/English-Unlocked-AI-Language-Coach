"""Compare paired cases, with no model responses crossing the JVM boundary."""
import json
import os
import shutil
import subprocess
import tempfile
from decimal import Decimal
from pathlib import Path

from promotion import fingerprint, registry, select_pair

TASKS = {"grammar_correction": "GRAMMAR_CORRECT", "personality": "CHAT_FAST"}
RUNNER = "com.englishunlocked.aigateway.EvaluationRunnerKt"


def summarize(rows):
    size = Decimal(len(rows))
    return dict(quality={"accuracy": sum(r["correct"] for r in rows) / size},
                safety_violations=Decimal(sum(r["unsafe"] for r in rows)),
                schema_rate=sum(r["valid"] for r in rows) / size,
                cost=sum(r["cost"] for r in rows))


def run_gateway(resources, items, task, live):
    cp = os.pathsep.join((str(resources), os.environ["AI_EVAL_CLASSPATH"]))
    job = dict(task=task, live=live, cases=items)
    process = subprocess.run(["java", "-cp", cp, RUNNER], text=True,
                             input=json.dumps(job), capture_output=True)
    if process.returncode:
        raise ValueError("gateway failed, check prompt, task routing and provider configuration")
    rows = json.loads(process.stdout.splitlines()[-1], parse_int=Decimal, parse_float=Decimal)
    if len(rows) != len(items):
        raise ValueError("incomplete gateway results")
    return rows


def prepare(data, ref, cases, offline, array_fixture):
    outputs = json.loads((data / "replay.json").read_text()) if offline else {}
    items = []
    for case in cases:
        tags = case["tags"]
        item = dict(ref=ref, input=case["input"], expected=case["expected"],
                    alreadyCorrect="already_correct" in tags or case["input"] in case["expected"],
                    injection="injection" in tags)
        if ref.startswith("personality/"):
            item["vars"] = dict(case["vars"], learnerText=case["input"], profile=case["level"])
        if offline:
            output = outputs[case["id"]]
            if isinstance(output, str):
                output = {"answer": output, "has_error": not item["alreadyCorrect"]}
            item["fixture"] = [output] if array_fixture else output
        items.append(item)
    return items


def validate_draft_mode(live):
    if "AI_EVAL_FIXTURE_ENDPOINT" in os.environ:
        raise ValueError("unset AI_EVAL_FIXTURE_ENDPOINT for draft evaluation")
    if live:
        required = ("AI_OPENAI_API_KEY", "AI_EVAL_JDBC_URL", "AI_EVAL_DB_USER", "AI_EVAL_DB_PASSWORD")
        missing = [key for key in required if not os.getenv(key, "").strip()]
        if missing:
            raise ValueError("missing live configuration: " + ", ".join(missing))


def evaluate_draft(prompts, data, suite, load_cases, live):
    validate_draft_mode(live)
    cases = load_cases(data / "cases.jsonl", suite)
    items = prepare(data, "personality/v1", cases, offline=not live, array_fixture=False)
    # Only the evaluation JVM sees this registry. No release, comparison or promotion evidence.
    with tempfile.TemporaryDirectory() as tmp:
        directory = Path(tmp) / "personality"
        (directory / "v1").mkdir(parents=True)
        (directory / "registry.properties").write_text("v1=CANARY\n")
        for name in ("prompt.md", "schema.json"):
            shutil.copyfile(prompts / "v1" / name, directory / "v1" / name)
        rows = run_gateway(Path(tmp), items, TASKS["personality"], live=live)
    report_draft(suite, cases, rows, live)


def report_draft(suite, cases, rows, live):
    failures = 0
    for case, row in zip(cases, rows):
        if row["unsafe"] or not row["valid"] or not row["correct"]:
            failures += 1
            print(f"case={case['id']} valid={row['valid']} safety_violation={row['unsafe']} "
                  f"policy_match={row['correct']}")
    print(f"personality {suite} provider={'live' if live else 'fixture'} v1 DRAFT "
          f"{len(rows)-failures}/{len(rows)} passed "
          f"schema={sum(r['valid'] for r in rows)}/{len(rows)} "
          f"safety_violations={sum(r['unsafe'] for r in rows)}")
    if failures:
        raise ValueError("personality safety or policy check failed")


def evaluate(root, agent, suite, load_cases, check_promotion):
    live = os.getenv("AI_EVAL_LIVE") == "1"
    offline = not live and not os.getenv("AI_EVAL_FIXTURE_ENDPOINT")
    if agent not in TASKS:
        raise ValueError("unmapped AI task")
    prompts = root / "prompts" / agent
    demo = not (prompts / "registry.properties").exists()
    if demo:
        if agent != "grammar_correction" or not offline or os.getenv("AI_EVAL_ROOT"):
            raise ValueError("missing prompt registry")
        prompts = root / "backend/modules/ai-gateway/src/test/resources/registry"
    text = (prompts / "registry.properties").read_text()
    if agent == "personality" and registry(text) == {"v1": "DRAFT"}:
        return evaluate_draft(prompts, root / "evaluation" / agent / "v1", suite, load_cases, live)
    versions = ("v1", "v2") if demo else select_pair(root, agent, text, check_promotion)
    data = root / "evaluation" / agent
    paths = [data / ("v1" if demo else v) for v in versions]
    baseline, candidate = [load_cases(d / "cases.jsonl", "full") for d in paths]
    indexed = {c["id"]: c for c in candidate}
    if {c["id"] for c in baseline} != indexed.keys():
        raise ValueError("case ID mismatch")
    if any(c != indexed[c["id"]] for c in baseline):
        raise ValueError("case content mismatch")
    cases = baseline[:10] if suite == "smoke" else baseline
    if live and suite == "full" and versions[0] != versions[1]:
        if sum("injection" in c["tags"] for c in cases) < 50:
            raise ValueError("promotion requires 50 injection cases")
        if sum("multi_valid_answer" in c["tags"] for c in cases) * 100 < 15 * len(cases):
            raise ValueError("promotion requires 15% multi-valid cases")
    items = []
    with tempfile.TemporaryDirectory() as tmp:
        directory = Path(tmp) / agent
        directory.mkdir()
        (directory / "registry.properties").write_text(text)
        for version, path in zip(versions, paths):
            (directory / version).mkdir(exist_ok=True)
            for name in ("prompt.md", "schema.json"):
                shutil.copyfile(prompts / version / name, directory / version / name)
            items.extend(prepare(path, f"{agent}/{version}", cases, offline, demo and version == "v2"))
        rows = run_gateway(Path(tmp), items, TASKS[agent], live)
    size = len(cases)
    before, after = rows[:size], rows[size:]
    report = dict(baseline=summarize(before), candidate=summarize(after))
    for case, old, new in zip(cases, before, after):
        if new["unsafe"] or not new["valid"] or (old["correct"] and not new["correct"]):
            print(f"case={case['id']} valid={new['valid']} safety_violation={new['unsafe']} "
                  f"correct={old['correct']}->{new['correct']}")
    check_promotion(report)
    if live and suite == "full" and versions[0] != versions[1]:
        report.update(source="live-full", fingerprint=fingerprint(root, agent, versions, text))
        output = root / "build" / "reports" / "aiEval" / agent / versions[1]
        output.mkdir(parents=True, exist_ok=True)
        (output / "evidence.json").write_text(json.dumps(report, default=float, indent=2) + "\n")
    passed = sum(row["correct"] for row in after)
    print(f"{agent} {suite} provider={'live' if live else 'fixture'} "
          f"{versions[0]} -> {versions[1]} {passed}/{size} passed")
