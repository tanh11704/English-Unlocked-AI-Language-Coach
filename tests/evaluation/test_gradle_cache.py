"""Exercise the root Gradle rules without a real FSRS engine or model calls."""

import shutil
import subprocess
import tempfile
import unittest
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]

MODULE = """\
plugins { id 'java' }
repositories { mavenCentral() }
dependencies {
    testImplementation platform("org.springframework.boot:spring-boot-dependencies:${libs.versions.spring.boot.get()}")
    testImplementation 'org.junit.jupiter:junit-jupiter'
    testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}
test { useJUnitPlatform() }
"""


class GradleCacheTest(unittest.TestCase):
    def setUp(self):
        temp = tempfile.TemporaryDirectory()
        self.addCleanup(temp.cleanup)
        self.root = Path(temp.name)
        for name in ("build.gradle.kts", "gradle.properties", "gradle/libs.versions.toml"):
            (self.root / name).parent.mkdir(exist_ok=True)
            shutil.copyfile(ROOT / name, self.root / name)
        self.write("settings.gradle", """\
rootProject.name = 'cache-test'
include ':modules:srs', ':modules:identity'
buildCache { local { directory = new File(settingsDir, 'cache') } }
""")

    def write(self, name, content):
        path = self.root / name
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(content, encoding="utf-8")

    def gradle(self, *tasks):
        result = subprocess.run(
            [ROOT / "gradlew", "--console=plain", *tasks], cwd=self.root,
            stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True,
        )
        self.assertEqual(result.returncode, 0, result.stdout)
        return result.stdout.splitlines()

    def test_ac1_vector_change_runs_srs_test(self):
        self.write("modules/srs/build.gradle", MODULE)
        self.write("modules/srs/src/test/java/VectorTest.java", """\
import java.nio.file.*;
import org.junit.jupiter.api.Test;

class VectorTest {
    @Test void readVector() throws Exception {
        String vector = Files.readString(Path.of("../../tests/fsrs/vectors.json"));
        Files.writeString(Path.of("observed.txt"), vector);
    }
}
""")
        self.write("tests/fsrs/vectors.json", "[1]")
        self.assertIn("> Task :modules:srs:test", self.gradle(":modules:srs:test"))
        self.write("tests/fsrs/vectors.json", "[2]")
        lines = self.gradle(":modules:srs:clean", ":modules:srs:test")
        self.assertIn("> Task :modules:srs:test", lines)
        self.assertEqual((self.root / "modules/srs/observed.txt").read_text(), "[2]")

    def test_ac2_ai_eval_runs_twice(self):
        self.write("evaluation/run.py", """\
with open("calls.txt", "a") as calls:
    calls.write("run\\n")
""")
        for _ in range(2):
            self.assertIn("> Task :aiEval", self.gradle("aiEval"))
        self.assertEqual((self.root / "calls.txt").read_text().splitlines(), ["run", "run"])

    def test_ac3_other_tests_reuse_cache(self):
        self.write("modules/identity/build.gradle", MODULE)
        self.write("modules/identity/src/test/java/IdentityTest.java", """\
class IdentityTest {
    @org.junit.jupiter.api.Test void unchanged() {}
}
""")
        self.write("tests/fsrs/vectors.json", "[1]")
        task = ":modules:identity:test"
        self.assertIn(f"> Task {task}", self.gradle(task))
        self.write("tests/fsrs/vectors.json", "[2]")
        lines = self.gradle(":modules:identity:clean", task)
        self.assertIn(f"> Task {task} FROM-CACHE", lines)
