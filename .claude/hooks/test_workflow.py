"""Smoke tests for Claude Code workflow wiring, not agent execution."""
from pathlib import Path
import json
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]


def skill(name):
    return (ROOT / "skills" / name / "SKILL.md").read_text()


class WorkflowTests(unittest.TestCase):
    def test_frontmatter_and_links(self):
        manual = {"story", "new-module", "new-prompt", "verify"}
        for name in manual | {"tdd", "learning-ux"}:
            path = ROOT / "skills" / name / "SKILL.md"
            with self.subTest(name=name):
                header, metadata, body = path.read_text().split("---", 2)
                self.assertEqual(header, "")
                fields = dict(line.split(": ", 1) for line in metadata.strip().splitlines())
                self.assertEqual(name, fields["name"])
                self.assertEqual("true" if name in manual else "false",
                                 fields.get("disable-model-invocation", "false"))
                tools = fields["allowed-tools"]
                if name == "story":
                    self.assertIn("Agent(english-teacher)", tools)
                    self.assertIn("mcp__atlassian__getJiraIssue", tools)
                if name in {"tdd", "verify", "new-module", "new-prompt"}:
                    self.assertIn("Bash(mise exec -- ./gradlew", tools)
                for link in re.findall(r"\]\(([^)]+)\)", body):
                    if not link.startswith("https://"):
                        self.assertTrue((path.parent / link).is_file(), link)

    def test_story_atlassian_tools_are_known_and_read_only(self):
        known = {"getJiraIssue", "getConfluenceContent", "searchConfluence"}
        servers = {"atlassian", "claude_ai_Atlassian"}
        metadata = skill("story").split("---", 2)[1]
        tools = dict(line.split(": ", 1) for line in metadata.strip().splitlines())["allowed-tools"]
        mcp = [t.strip() for t in tools.split(",") if t.strip().startswith("mcp__")]
        self.assertTrue(mcp)
        for tool in mcp:
            with self.subTest(tool=tool):
                _, server, name = tool.split("__", 2)
                self.assertIn(server, servers)
                self.assertIn(name, known)
        project_servers = json.loads((ROOT.parent / ".mcp.json").read_text())["mcpServers"]
        self.assertIn("atlassian", project_servers)

    def test_ktlint_version_matches_gradle(self):
        repo = ROOT.parent
        mise = re.search(r'^ktlint\s*=\s*"([^"]+)"', (repo / "mise.toml").read_text(), re.M)
        catalog = re.search(r'^ktlint\s*=\s*"([^"]+)"',
                            (repo / "gradle/libs.versions.toml").read_text(), re.M)
        self.assertIsNotNone(mise)
        self.assertIsNotNone(catalog)
        self.assertEqual(catalog[1], mise[1])
        conventions = repo / "build-logic/src/main/kotlin/eu.kotlin-conventions.gradle.kts"
        self.assertIn('findVersion("ktlint")', conventions.read_text())

    def test_session_start_preserves_clear(self):
        settings = json.loads((ROOT / "settings.json").read_text())
        matcher = settings["hooks"]["SessionStart"][0]["matcher"]
        self.assertIsNone(re.search(matcher, "clear"))

    def test_prompt_examples(self):
        examples = (ROOT / "skills/new-prompt/cases.example.jsonl").read_text().splitlines()
        cases = {case["id"]: case["expected"] for case in map(json.loads, examples)}
        self.assertIn("rubric", cases["grammar-01"])

    def test_planning_agent_is_read_only(self):
        agent = ROOT / "agents" / "english-teacher.md"
        self.assertTrue(agent.is_file())
        metadata = agent.read_text().split("---")[1].splitlines()
        self.assertIn("name: english-teacher", metadata)
        self.assertIn("tools: Read, Grep, Glob", metadata)

    def test_story_requires_teacher_and_plan_template(self):
        story = skill("story")
        self.assertIn("english-teacher", story)
        self.assertIn("plan.md", story)
        self.assertTrue((ROOT / "skills/story/plan.md").is_file())

    def test_tdd_evidence_reaches_review(self):
        for name in ("tdd", "new-module", "new-prompt", "verify"):
            with self.subTest(name=name):
                self.assertTrue((ROOT / "skills" / name / "SKILL.md").is_file())
                for phase in ("Red", "Green", "Refactor"):
                    self.assertIn(phase, skill(name))
        self.assertIn("english-teacher", skill("verify"))
        self.assertIn("Red", (ROOT / "agents/reviewer.md").read_text())


if __name__ == "__main__":
    unittest.main()
