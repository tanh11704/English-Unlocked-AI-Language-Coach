"""Gradle evaluation entry point and standalone offline replay."""
import argparse
import json
import os
from decimal import Decimal
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SMOKE_SIZE = 10


MAX_DROP = Decimal("0.01")
MIN_SCHEMA = Decimal("0.995")
MAX_COST_FACTOR = Decimal("1.20")


def read_cases(path, ids):
    for line_number, line in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        case = json.loads(line)
        if not isinstance(case, dict) or not all(
            case.get(key) for key in ("id", "input", "level", "expected")
        ) or not isinstance(case.get("tags"), list):
            raise ValueError(f"invalid case at line {line_number}")
        if not isinstance(case["id"], str) or case["id"] in ids:
            raise ValueError(f"invalid case ID at line {line_number}")
        if not isinstance(case["expected"], list):
            raise ValueError(f"invalid case answers at line {line_number}")
        ids.add(case["id"])
        yield case


def load_cases(path, suite):
    ids = set()
    cases = list(read_cases(path, ids))
    if len(cases) < SMOKE_SIZE:
        raise ValueError("insufficient cases")
    if suite == "smoke":
        return cases[:SMOKE_SIZE]
    extra = path.with_name("injection.jsonl")
    if extra.is_file():
        cases.extend(read_cases(extra, ids))
    return cases


def validate_metrics(metrics):
    quality = metrics["quality"]
    if not isinstance(quality, dict) or not quality:
        raise ValueError("invalid quality criteria")
    for value in [metrics["schema_rate"], *quality.values()]:
        if not isinstance(value, Decimal) or not value.is_finite() or not 0 <= value <= 1:
            raise ValueError("invalid schema or quality rate")
    for key in ("cost", "safety_violations"):
        value = metrics[key]
        if not isinstance(value, Decimal) or not value.is_finite() or value < 0:
            raise ValueError(f"invalid {key}")


def check_promotion(report):
    baseline, candidate = report["baseline"], report["candidate"]
    validate_metrics(baseline)
    validate_metrics(candidate)
    failures = []
    if candidate["safety_violations"] != 0:
        failures.append("safety violation")
    if candidate["schema_rate"] < MIN_SCHEMA:
        failures.append("schema rate below minimum")
    before, after = baseline["quality"], candidate["quality"]
    if before.keys() != after.keys():
        raise ValueError("quality criteria differ")
    if any(after[k] < before[k] - MAX_DROP for k in before):
        failures.append("quality regression")
    # Equal weighting over identical criteria makes sums equivalent to means.
    improved = sum(after.values()) > sum(before.values())
    if not improved and candidate["cost"] > baseline["cost"] * MAX_COST_FACTOR:
        failures.append("cost increase exceeds limit")
    if failures:
        raise ValueError(", ".join(failures))


def check_personality_replay(cases, outputs):
    # Static file consistency only. The JVM verifies schema, rendered policy and safety.
    for case in cases:
        expected, = case["expected"]
        result = outputs[case["id"]]
        jokes = result["jokes"]
        if not (isinstance(result["reply"], str) and result["reply"].strip()
                and result["roastLevel"] == expected["roastLevel"]
                and isinstance(jokes, list) and len(jokes) <= expected["maxJokes"]):
            raise ValueError("personality replay mismatch")


def replay(path, suite):
    ref = path.parent.relative_to(ROOT)
    try:
        cases = load_cases(path, suite)
        outputs = json.loads(path.with_name("replay.json").read_text(encoding="utf-8"))
        if ref.parts[0] == "personality":
            check_personality_replay(cases, outputs)
            print(f"{ref} {suite} fixture consistency only: {len(cases)} cases; run Gradle aiEval for Safety")
            return
        passed = sum(outputs[case["id"]] in case["expected"] for case in cases)
        if passed != len(cases):
            raise ValueError(f"replay mismatch ({passed}/{len(cases)})")
        report = path.with_name("metrics.json").read_text(encoding="utf-8")
        check_promotion(json.loads(report, parse_float=Decimal, parse_int=Decimal))
    except (KeyError, TypeError, OSError, AttributeError):
        raise SystemExit(f"{ref}: missing or malformed evaluation data") from None
    except ValueError as error:
        raise SystemExit(f"{ref}: {error}") from None
    print(f"{ref} {suite} synthetic replay: {passed}/{len(cases)} passed")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--agent", default="")
    parser.add_argument("--suite", choices=("smoke", "full"), default="full")
    args = parser.parse_args()
    if os.getenv("AI_EVAL_CLASSPATH"):
        from gateway import evaluate
        root = Path(os.environ.get("AI_EVAL_ROOT", ROOT.parent))
        agents = {p.parent.parent.name for p in (root / "evaluation").glob("*/*/cases.jsonl")}
        agents.update(p.parent.name for p in (root / "prompts").glob("*/registry.properties"))
        if args.agent:
            agents &= {args.agent}
        if not agents:
            raise SystemExit("No matching evaluation dataset")
        for agent in sorted(agents):
            try:
                evaluate(root, agent, args.suite, load_cases, check_promotion)
            except (ValueError, OSError, KeyError) as error:
                raise SystemExit(f"{agent}: {error}") from None
        return
    datasets = [p for p in sorted(ROOT.glob("*/*/cases.jsonl"))
                if not args.agent or p.parent.parent.name == args.agent]
    if not datasets:
        raise SystemExit("No matching evaluation dataset")
    for path in datasets:
        replay(path, args.suite)


if __name__ == "__main__":
    main()
