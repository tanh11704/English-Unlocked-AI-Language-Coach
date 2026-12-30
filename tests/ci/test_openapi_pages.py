"""Checks the static Swagger UI page and GitHub Pages deployment workflow."""
import re
import unittest

from workflow import ROOT, load_workflow, steps_of

WORKFLOW = "openapi-pages.yml"
INDEX_HTML = ROOT / "api/docs/index.html"
PINNED_SWAGGER_VERSION = "5.36.0"


class OpenApiPagesWorkflowTest(unittest.TestCase):
    def setUp(self):
        self.workflow = load_workflow(WORKFLOW)
        self.assertTrue(self.workflow, f".github/workflows/{WORKFLOW} is missing")

    def test_triggers_on_main_spec_changes_and_manual_dispatch(self):
        on = self.workflow["on"]
        self.assertIn("workflow_dispatch", on)
        push = on["push"]
        self.assertIn("main", push["branches"])
        paths = set(push["paths"])
        self.assertTrue(
            {"api/API_SPEC.yaml", "api/docs/**", ".github/workflows/openapi-pages.yml"} <= paths,
            f"Unexpected paths: {sorted(paths)}",
        )

    def test_permissions_and_concurrency_are_strict(self):
        self.assertEqual(
            {"contents": "read", "pages": "write", "id-token": "write"},
            self.workflow["permissions"],
        )
        self.assertEqual(
            {"group": "pages", "cancel-in-progress": False},
            self.workflow["concurrency"],
        )

    def test_jobs_within_timeout_and_actions_pinned_by_sha(self):
        jobs = self.workflow["jobs"]
        for name, job in jobs.items():
            with self.subTest(job=name):
                self.assertLessEqual(int(job["timeout-minutes"]), 10)
        for step in steps_of(self.workflow):
            if "uses" in step:
                with self.subTest(uses=step["uses"]):
                    self.assertRegex(step["uses"], r"@[0-9a-f]{40}$")
            if step.get("uses", "").startswith("actions/checkout@"):
                self.assertFalse(step.get("with", {}).get("persist-credentials", True))

    def test_builds_static_site_and_deploys_to_github_pages(self):
        steps = steps_of(self.workflow)
        build_run = "\n".join(s.get("run", "") for s in steps)
        self.assertIn("api/docs/index.html", build_run)
        self.assertIn("api/API_SPEC.yaml", build_run)
        self.assertIn(".nojekyll", build_run)
        self.assertTrue(any(s.get("uses", "").startswith("actions/upload-pages-artifact@") for s in steps))
        deploy = self.workflow["jobs"]["deploy"]
        self.assertEqual("github-pages", deploy["environment"]["name"])
        self.assertTrue(
            any(s.get("uses", "").startswith("actions/deploy-pages@") for s in deploy["steps"])
        )


class OpenApiPagesHtmlTest(unittest.TestCase):
    def test_static_swagger_ui_is_pinned_sri_verified_and_read_only(self):
        self.assertTrue(INDEX_HTML.is_file(), "api/docs/index.html is missing")
        html = INDEX_HTML.read_text(encoding="utf-8")
        self.assertIn("./API_SPEC.yaml", html)
        self.assertIn("supportedSubmitMethods: []", html)
        self.assertNotIn("localhost", html.lower())
        cdn_urls = re.findall(r"https://cdn\.jsdelivr\.net/npm/swagger-ui-dist@([^/]+)/", html)
        self.assertGreaterEqual(len(cdn_urls), 3)
        for ver in cdn_urls:
            self.assertEqual(PINNED_SWAGGER_VERSION, ver)
        self.assertGreaterEqual(len(re.findall(r'integrity="sha384-[A-Za-z0-9+/=]+"', html)), 3)
        self.assertGreaterEqual(len(re.findall(r'crossorigin="anonymous"', html)), 3)


if __name__ == "__main__":
    unittest.main()
