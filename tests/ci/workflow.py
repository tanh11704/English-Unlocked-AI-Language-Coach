"""Read the CI workflows with Ruby's standard YAML parser (no pip install)."""
import json
import subprocess
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
WORKFLOWS = ROOT / ".github/workflows"
SCRIPTS = ROOT / ".github/scripts"


def load_workflow(name):
    """Return the parsed workflow with the trigger block under 'on', or {} if missing."""
    path = WORKFLOWS / name
    if not path.is_file():
        return {}
    raw = subprocess.check_output(
        ["ruby", "-ryaml", "-rjson", "-e", "puts YAML.safe_load(STDIN.read).to_json"],
        input=path.read_bytes(),
    )
    workflow = json.loads(raw)
    # YAML 1.1 interprets an unquoted 'on' key as true.
    if "true" in workflow:
        workflow["on"] = workflow.pop("true")
    return workflow


def load_ci():
    workflow = load_workflow("ci.yml")
    if not workflow:
        return {}, {}
    return workflow.get("on", {}), workflow["jobs"]


def steps_of(workflow):
    return [step for job in workflow.get("jobs", {}).values() for step in job.get("steps", [])]


def step_index(steps, predicate):
    return next((i for i, step in enumerate(steps) if predicate(step)), -1)
