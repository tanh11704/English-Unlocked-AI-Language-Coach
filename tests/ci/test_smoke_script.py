"""AC6 smoke test: health and db UP, Flyway history clean, prod profile, no fixed secrets."""
import json
import os
import socket
import subprocess
import threading
import time
import unittest
from http.server import BaseHTTPRequestHandler, HTTPServer

from workflow import SCRIPTS

SCRIPT = SCRIPTS / "smoke-test.sh"


def call(function, *args):
    """Source the script in library mode and call one of its checks."""
    if not SCRIPT.is_file():
        raise AssertionError(f"{SCRIPT.name} is missing")
    return subprocess.run(
        ["bash", "-c", f'SMOKE_TEST_LIB=1 source "$0"; {function} "$@"', str(SCRIPT), *args],
        capture_output=True,
        text=True,
    ).returncode


def health(status, db=None):
    body = {"status": status}
    if db is not None:
        body["components"] = {"db": {"status": db}}
    return json.dumps(body)


class HealthCheckTest(unittest.TestCase):
    def test_passes_only_when_status_and_db_are_up(self):
        self.assertEqual(0, call("assert_health_up", health("UP", db="UP")))
        for body in (health("DOWN", db="UP"), health("UP", db="DOWN"), health("UP"), "not json"):
            with self.subTest(body=body):
                self.assertNotEqual(0, call("assert_health_up", body))


class FlywayHistoryTest(unittest.TestCase):
    def test_passes_only_with_a_successful_migration_and_no_failure(self):
        self.assertEqual(0, call("assert_flyway_history", "1", "0"))
        for success, failed in (("0", "0"), ("3", "1"), ("", "0")):
            with self.subTest(success=success, failed=failed):
                self.assertNotEqual(0, call("assert_flyway_history", success, failed))


class HealthyHandler(BaseHTTPRequestHandler):
    def do_GET(self):
        body = health("UP", db="UP").encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, *args):
        pass


class WaitForHealthTest(unittest.TestCase):
    def test_returns_as_soon_as_the_app_is_healthy(self):
        server = HTTPServer(("127.0.0.1", 0), HealthyHandler)
        threading.Thread(target=server.serve_forever, daemon=True).start()
        try:
            url = f"http://127.0.0.1:{server.server_port}/actuator/health"
            self.assertEqual(0, call("wait_for_health", url, "10"))
        finally:
            server.shutdown()

    def test_gives_up_within_the_deadline_when_the_app_never_answers(self):
        # Accepts TCP connections but never replies: curl without --max-time would hang forever.
        listener = socket.socket()
        listener.bind(("127.0.0.1", 0))
        listener.listen(16)
        try:
            url = f"http://127.0.0.1:{listener.getsockname()[1]}/actuator/health"
            started = time.monotonic()
            self.assertEqual(1, call("wait_for_health", url, "3"), "must report a timeout, not hang or crash")
            self.assertLess(time.monotonic() - started, 3 + 5 + 3, "deadline plus one --max-time")
        finally:
            listener.close()


class ContainerSetupTest(unittest.TestCase):
    def test_runs_prod_profile_against_real_postgres_with_generated_password(self):
        self.assertTrue(SCRIPT.is_file(), f"{SCRIPT.name} is missing")
        self.assertTrue(os.access(SCRIPT, os.X_OK), "script must be executable")
        text = SCRIPT.read_text()
        self.assertIn("pgvector/pgvector:pg16", text, "same database image as infra/docker-compose.yml")
        self.assertIn("SPRING_PROFILES_ACTIVE=prod", text)
        self.assertIn("openssl rand", text, "password must be generated per run")
        self.assertIn("::add-mask::", text, "generated password must be masked in logs")
        self.assertIn("flyway_schema_history", text)
        self.assertIn("trap", text, "containers must be removed on exit")

    def test_each_health_request_is_bounded_and_app_logs_are_printed_on_failure(self):
        self.assertTrue(SCRIPT.is_file(), f"{SCRIPT.name} is missing")
        text = SCRIPT.read_text()
        self.assertIn("curl -s --max-time 5", text)
        cleanup = text[text.index("cleanup() {"):text.index("trap cleanup EXIT")]
        self.assertIn("docker logs", cleanup, "app logs must be printed when the smoke test fails")


if __name__ == "__main__":
    unittest.main()
