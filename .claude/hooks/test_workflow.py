"""Smoke tests for Claude Code workflow wiring, not agent execution."""
from pathlib import Path
import json
import re
import unittest

ROOT = Path(__file__).resolve().parents[1]


def skill(name):
    return (ROOT / "skills" / name / "SKILL.md").read_text()


def agent_docs():
    repo = ROOT.parent
    return [*ROOT.rglob("*.md"), repo / "CLAUDE.md", *repo.glob("AGENTS.md"),
            *repo.glob("*/AGENTS.md"), *repo.glob("apps/*/AGENTS.md")]


def gradle_allow_errors(allow, settings_gradle):
    """Problems with the Gradle entries of the allow list."""
    gradle = {rule for rule in allow if rule.startswith("Bash(mise exec -- ./gradlew")}
    projects = [p for block in re.findall(r"include\(([^)]*)\)", settings_gradle)
                for p in re.findall(r'"(:[^"]+)"', block)]
    dirs = dict(re.findall(r'project\("(:[^"]+)"\)\.projectDir = file\("([^"]+)"\)', settings_gradle))
    # A project without src/test has no test task worth allowing.
    tested = [f"{p}:test" for p in projects
              if p not in dirs or (ROOT.parent / dirs[p] / "src/test").is_dir()]
    tasks = ["test", "build", "classes", ":modules:identity:test :app:test",
             *tested, *(f"{p}:classes" for p in projects)]
    expected = {f"Bash(mise exec -- ./gradlew {task})" for task in tasks}
    expected |= {f"Bash(mise exec -- ./gradlew {task} --tests *)" for task in tested}
    return sorted(f"missing {rule}" for rule in expected - gradle) + \
        sorted(f"unexpected {rule}" for rule in gradle - expected)


def body_lines(path):
    """Numbered lines outside the YAML frontmatter (allowed-tools, paths)."""
    lines = path.read_text().splitlines()
    start = lines.index("---", 1) + 1 if lines and lines[0] == "---" else 0
    return list(enumerate(lines, 1))[start:]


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

    def test_allow_lists_exact_gradle_commands(self):
        allow = json.loads((ROOT / "settings.json").read_text())["permissions"]["allow"]
        settings = (ROOT.parent / "settings.gradle.kts").read_text()
        self.assertEqual([], gradle_allow_errors(allow, settings))
        for rule in allow:
            with self.subTest(rule=rule):
                # The only wildcard allowed is a test filter on an exact task.
                self.assertNotIn("*", rule.removesuffix(" --tests *)"))

    def test_allow_follows_included_modules(self):
        allow = json.loads((ROOT / "settings.json").read_text())["permissions"]["allow"]
        settings = (ROOT.parent / "settings.gradle.kts").read_text()
        module = ":modules:workflow-fixture"
        self.assertNotIn(module, settings)
        added = settings + f'\ninclude("{module}")\n'
        reminded = [f"Bash(mise exec -- ./gradlew {module}:{task})"
                    for task in ("test", "test --tests *", "classes")]
        with self.subTest("new module with the entries /new-module asks for"):
            self.assertEqual([], gradle_allow_errors(allow + reminded, added))
        with self.subTest("new module without its entries"):
            self.assertEqual([f"missing {rule}" for rule in sorted(reminded)],
                             gradle_allow_errors(allow, added))
        with self.subTest("project that is not included"):
            ghost = "Bash(mise exec -- ./gradlew :modules:ghost:test)"
            self.assertEqual([f"unexpected {ghost}"], gradle_allow_errors(allow + [ghost], settings))
        with self.subTest("test filter on a compile task"):
            wide = "Bash(mise exec -- ./gradlew :app:classes --tests *)"
            self.assertEqual([f"unexpected {wide}"], gradle_allow_errors(allow + [wide], settings))

    def test_commit_is_denied_not_asked(self):
        permissions = json.loads((ROOT / "settings.json").read_text())["permissions"]
        self.assertTrue({"Bash(git commit)", "Bash(git commit *)"} <= set(permissions["deny"]))
        for rule in permissions["ask"] + permissions["allow"]:
            with self.subTest(rule=rule):
                self.assertFalse(rule.startswith("Bash(git commit"))

    def test_new_module_reminds_allow_entries(self):
        body = skill("new-module")
        self.assertIn(".claude/settings.json", body)
        self.assertIn(":modules:<name>:test --tests *", body)

    def test_agent_docs_run_gradle_through_mise(self):
        repo = ROOT.parent
        for path in agent_docs():
            for number, line in enumerate(path.read_text().splitlines(), 1):
                for match in re.finditer(r"\./gradlew", line):
                    with self.subTest(file=str(path.relative_to(repo)), line=number):
                        self.assertTrue(line[:match.start()].endswith("mise exec -- "), line.strip())

    def test_ai_prompt_rule_defers_to_agents_section_5(self):
        agents = (ROOT.parent / "AGENTS.md").read_text()
        section = agents.split("## 5.", 1)[1].split("\n## ", 1)[0]
        # Always-loaded rules that keep AI feedback reliable live in §5, not only in a path rule.
        for kept in ("<user_content>", "≥10 case", "JSON Schema", "deterministic", "NO_FABRICATION"):
            with self.subTest(section_5=kept):
                self.assertIn(kept, section)
        rule = (ROOT / "rules/ai-prompts.md").read_text()
        self.assertIn("AGENTS.md", rule)
        self.assertIn("prompt_version", rule)
        for repeated in ("user_content", "10 case", "aiEval", "inline", "AiTask", "deterministic",
                         "NO_FABRICATION"):
            with self.subTest(rule_repeats=repeated):
                self.assertNotIn(repeated, rule)

    def test_missing_tools_name_their_ticket(self):
        repo = ROOT.parent
        tickets = {"aiEval": "EUALC-22", "evaluation/": "EUALC-22", "vectors.json": "EUALC-32"}
        for path in agent_docs():
            for number, line in body_lines(path):
                for name, ticket in tickets.items():
                    if name in line:
                        with self.subTest(file=str(path.relative_to(repo)), line=number, name=name):
                            self.assertIn(ticket, line)
                            self.assertIn("chưa có", line)
        agents = (repo / "AGENTS.md").read_text()
        # A missing tool is a blocker, never a reason to skip the check.
        for name in ("aiEval", "vectors.json"):
            with self.subTest(blocker=name):
                line = next((l for l in agents.splitlines() if name in l and "chưa có" in l), "")
                self.assertIn("không merge", line)

    def test_examples_use_placeholder_ticket(self):
        repo = ROOT.parent
        for path in agent_docs():
            for number, line in enumerate(path.read_text().splitlines(), 1):
                with self.subTest(file=str(path.relative_to(repo)), line=number):
                    # EUALC-123 is the real iOS ticket, not an example.
                    self.assertNotIn("EUALC-123", line)

    def test_allow_lists_safe_makefile_automation_commands(self):
        allow = set(json.loads((ROOT / "settings.json").read_text())["permissions"]["allow"])
        expected = {
            "Bash(make help)",
            "Bash(make gen)",
            "Bash(make gen-openapi)",
            "Bash(make gen-web)",
            "Bash(make shell-lint)",
            "Bash(make check-ci)",
            "Bash(make backend-lint)",
            "Bash(make web-lint)",
            "Bash(make web-test)",
        }
        self.assertEqual([], sorted(expected - allow))

    def test_skills_and_reviewer_reflect_springdoc_orval_and_shell_lint(self):
        def parse(name):
            _, metadata, body = skill(name).split("---", 2)
            fields = dict(line.split(": ", 1) for line in metadata.strip().splitlines())
            return fields["allowed-tools"], body

        tdd_tools, tdd_body = parse("tdd")
        for token in ("Bash(make gen-openapi)", "Bash(make gen-web)", "Bash(make shell-lint)", "Bash(make check-ci)"):
            with self.subTest(skill="tdd", allowed_tools=token):
                self.assertIn(token, tdd_tools)
        for token in ("make gen-openapi", "make gen-web", "make shell-lint", "SpringDoc"):
            with self.subTest(skill="tdd", body=token):
                self.assertIn(token, tdd_body)

        verify_tools, verify_body = parse("verify")
        for token in ("Bash(make shell-lint)", "Bash(make check-ci)"):
            with self.subTest(skill="verify", allowed_tools=token):
                self.assertIn(token, verify_tools)
        for token in ("OpenApiSpecSyncTest", "make gen-openapi", "make gen-web", "make shell-lint"):
            with self.subTest(skill="verify", body=token):
                self.assertIn(token, verify_body)

        _, new_module_body = parse("new-module")
        for token in ("@Tag", "@Operation", "make gen-openapi"):
            with self.subTest(skill="new-module", body=token):
                self.assertIn(token, new_module_body)

        reviewer = (ROOT / "agents/reviewer.md").read_text()
        for token in (
            "apps/web/src/api/generated/",
            "make shell-lint",
            "Swagger UI",
            "prod",
            "english-teacher",
            "SRS phụ thuộc AI",
            "Không coi test xanh là bằng chứng duy nhất về chất lượng sư phạm",
        ):
            with self.subTest(agent="reviewer", token=token):
                self.assertIn(token, reviewer)


if __name__ == "__main__":
    unittest.main()
