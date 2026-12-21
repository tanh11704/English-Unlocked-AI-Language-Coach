"""Read the CI workflow with Ruby's standard YAML parser (no pip install)."""
import json
import subprocess
from pathlib import Path


def load_ci():
    path = Path(__file__).resolve().parents[2] / ".github/workflows/ci.yml"
    if not path.is_file():
        return {}, {}
    raw = subprocess.check_output(
        ["ruby", "-ryaml", "-rjson", "-e", "puts YAML.safe_load(STDIN.read).to_json"],
        input=path.read_bytes(),
    )
    workflow = json.loads(raw)
    # YAML 1.1 interprets an unquoted 'on' key as true.
    return workflow.get("on", workflow.get("true", {})), workflow["jobs"]
