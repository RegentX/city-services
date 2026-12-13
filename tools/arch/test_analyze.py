"""Тесты анализатора архитектуры tools/arch/analyze.py.

Запуск из корня проекта:
    python3 -m unittest tools/arch/test_analyze.py
"""

from __future__ import annotations

import io
import sys
import tempfile
import unittest
from contextlib import redirect_stdout
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))

import analyze  # noqa: E402

SETTINGS = """
rootProject.name = "demo"

include(":app")
include(":core:domain", ":core:data")
include(":core:designsystem")
// include(":old")
include(":feature:a")
include(":feature:b")
"""

BUILD_FILES = {
    "app": 'dependencies {\n    implementation(project(":core:domain"))\n    implementation(project(":core:data"))\n'
           '    implementation(project(":feature:a"))\n    implementation(project(":feature:b"))\n}\n',
    "core/domain": "dependencies {\n}\n",
    "core/data": 'dependencies {\n    implementation(project(":core:domain"))\n}\n',
    "core/designsystem": 'dependencies {\n    implementation(project(":core:domain"))\n}\n',
    "feature/a": 'dependencies {\n    implementation(project(":core:domain"))\n'
                 '    implementation(project(":core:designsystem"))\n}\n',
    "feature/b": 'dependencies {\n    implementation(project(":core:domain"))\n'
                 '    implementation(project(":core:designsystem"))\n}\n',
}

PKG = analyze.BASE_PACKAGE

SOURCES = {
    "core/domain/src/main/kotlin/domain/Repo.kt":
        f"package {PKG}.domain\n\ninterface Repo {{\n    fun load(): String\n}}\n",
    "core/data/src/main/kotlin/storage/Dao.kt":
        f"package {PKG}.storage\n\ninternal interface Dao {{\n    fun all(): List<String>\n}}\n",
    "core/data/src/main/kotlin/data/DataGraph.kt":
        f"package {PKG}.data\n\nimport {PKG}.domain.Repo\nimport {PKG}.storage.Dao\n\n"
        "class DataGraph(private val dao: Dao) {\n    val repo: Repo? = null\n}\n",
    "feature/a/src/main/kotlin/feature/a/AScreen.kt":
        f"package {PKG}.feature.a\n\nimport {PKG}.domain.Repo\n\nclass AScreen(val repo: Repo)\n",
    "feature/b/src/main/kotlin/feature/b/BScreen.kt":
        f"package {PKG}.feature.b\n\nimport {PKG}.domain.Repo\n\nclass BScreen(val repo: Repo)\n",
    "app/src/main/kotlin/App.kt":
        f"package {PKG}\n\nimport {PKG}.data.DataGraph\nimport {PKG}.feature.a.AScreen\n\n"
        "class App(val graph: DataGraph, val screen: AScreen)\n",
}


class ProjectFixture:
    """Временный многомодульный проект; тест меняет файлы и запускает анализ."""

    def __init__(self) -> None:
        self._tmp = tempfile.TemporaryDirectory()
        self.root = Path(self._tmp.name)
        self.write("settings.gradle.kts", SETTINGS)
        for module_dir, text in BUILD_FILES.items():
            self.write(f"{module_dir}/build.gradle.kts", text)
        for rel, text in SOURCES.items():
            self.write(rel, text)

    def write(self, rel: str, text: str) -> None:
        path = self.root / rel
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")

    def append(self, rel: str, text: str) -> None:
        path = self.root / rel
        path.write_text(path.read_text(encoding="utf-8") + text, encoding="utf-8")

    def violations(self) -> list[dict]:
        return analyze.analyze(self.root)["violations"]

    def close(self) -> None:
        self._tmp.cleanup()


class ParseGradleTest(unittest.TestCase):

    def test_settings_includes_skip_comments(self) -> None:
        self.assertEqual(
            analyze.parse_settings(SETTINGS),
            [":app", ":core:domain", ":core:data", ":core:designsystem", ":feature:a", ":feature:b"],
        )

    def test_project_dependencies_with_configurations(self) -> None:
        text = """
        dependencies {
            implementation(project(":core:domain"))
            api(project(path = ":core:designsystem"))
            // implementation(project(":feature:old"))
            /* implementation(project(":feature:older")) */
            testImplementation(project(":core:data"))
            implementation(libs.androidx.room.runtime)
        }
        """
        self.assertEqual(
            analyze.parse_dependencies(text),
            [("implementation", ":core:domain"), ("api", ":core:designsystem"), ("testImplementation", ":core:data")],
        )

    def test_test_dependencies_are_not_main_dependencies(self) -> None:
        module = analyze.Module(path=":feature:a", dir=Path("feature/a"),
                                deps=[("implementation", ":core:domain"), ("testImplementation", ":feature:b"),
                                      ("androidTestImplementation", ":app")])
        self.assertEqual(module.main_deps, {":core:domain"})

    def test_missing_settings_is_an_error(self) -> None:
        with tempfile.TemporaryDirectory() as tmp:
            with self.assertRaises(FileNotFoundError):
                analyze.load_modules(Path(tmp))


class StripCommentsTest(unittest.TestCase):

    def test_comments_are_removed_strings_are_kept(self) -> None:
        text = 'val a = "x // y" // comment\n/* block */val b = 1\n'
        self.assertEqual(analyze.strip_comments(text), 'val a = "x // y" \nval b = 1\n')

    def test_quote_char_literal_does_not_start_a_string(self) -> None:
        text = "val q = '\"' // comment\nval c = '\\'' // comment\nimport a.B\n"
        self.assertEqual(analyze.strip_comments(text), "val q = '\"' \nval c = '\\'' \nimport a.B\n")

    def test_raw_string_with_quotes_and_comment_markers(self) -> None:
        text = 'val r = """a "b" // not a comment""" // comment\nval s = """x""""\nimport a.B\n'
        self.assertEqual(
            analyze.strip_comments(text),
            'val r = """a "b" // not a comment""" \nval s = """x""""\nimport a.B\n',
        )


class RulesTest(unittest.TestCase):

    def setUp(self) -> None:
        self.project = ProjectFixture()

    def tearDown(self) -> None:
        self.project.close()

    def rules(self) -> list[str]:
        return [v["rule"] for v in self.project.violations()]

    def test_clean_project_has_no_violations(self) -> None:
        self.assertEqual(self.project.violations(), [])

    def test_module_graph_is_built_from_build_files(self) -> None:
        result = analyze.analyze(self.project.root)
        modules = {m["module"]: m for m in result["modules"]}
        self.assertEqual(len(modules), 6)
        self.assertEqual(modules[":core:domain"]["Ce"], 0)
        self.assertEqual(modules[":core:domain"]["Ca"], 5)
        self.assertEqual(result["cycles"]["modules"], [])

    def test_feature_dependency_on_other_feature_in_gradle(self) -> None:
        self.project.write("feature/a/build.gradle.kts",
                           'dependencies {\n    implementation(project(":core:domain"))\n'
                           '    implementation(project(":feature:b"))\n}\n')
        found = self.project.violations()
        self.assertEqual([v["rule"] for v in found], ["R16"])
        self.assertEqual(found[0]["file"], "feature/a/build.gradle.kts")
        self.assertIn(":feature:a → :feature:b", found[0]["detail"])

    def test_feature_import_from_other_feature(self) -> None:
        self.project.write("feature/a/src/main/kotlin/feature/a/AScreen.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.feature.b.BScreen\n\n"
                           "class AScreen(val other: BScreen)\n")
        found = self.project.violations()
        self.assertEqual([v["rule"] for v in found], ["R16"])
        self.assertEqual(found[0]["lines"], [5])

    def test_feature_import_from_data_module(self) -> None:
        self.project.write("feature/b/src/main/kotlin/feature/b/BScreen.kt",
                           f"package {PKG}.feature.b\n\nimport {PKG}.storage.Dao\n\n"
                           "class BScreen(val dao: Dao)\n")
        found = self.project.violations()
        self.assertEqual([v["rule"] for v in found], ["R3"])
        self.assertEqual(found[0]["file"], "feature/b/src/main/kotlin/feature/b/BScreen.kt")
        self.assertIn(":core:data", found[0]["detail"])

    def test_feature_gradle_dependency_on_data_module(self) -> None:
        self.project.append("feature/b/build.gradle.kts", 'dependencies {\n    implementation(project(":core:data"))\n}\n')
        self.assertEqual(self.rules(), ["R3"])

    def test_test_only_dependency_is_allowed(self) -> None:
        self.project.append("feature/b/build.gradle.kts",
                            'dependencies {\n    testImplementation(project(":feature:a"))\n}\n')
        self.assertEqual(self.rules(), [])

    def test_ui_gradle_dependency_on_app(self) -> None:
        self.project.append("feature/a/build.gradle.kts", 'dependencies {\n    implementation(project(":app"))\n}\n')
        self.assertIn("R1", self.rules())

    def test_designsystem_import_from_data_module(self) -> None:
        self.project.write("core/designsystem/src/main/kotlin/ui/Badge.kt",
                           f"package {PKG}.ui\n\nimport {PKG}.storage.Dao\n\nclass Badge(val dao: Dao)\n")
        self.assertEqual(self.rules(), ["R3"])

    def test_ui_dependency_on_app(self) -> None:
        self.project.write("feature/b/src/main/kotlin/feature/b/BScreen.kt",
                           f"package {PKG}.feature.b\n\nimport {PKG}.App\n\nclass BScreen(val app: App)\n")
        self.assertEqual(self.rules(), ["R1"])

    def test_domain_must_not_use_android_or_other_modules(self) -> None:
        self.project.write("core/domain/src/main/kotlin/domain/Repo.kt",
                           f"package {PKG}.domain\n\nimport android.content.Context\nimport {PKG}.storage.Dao\n\n"
                           "interface Repo {\n    fun load(context: Context, dao: Dao): String\n}\n")
        self.assertEqual(sorted(self.rules()), ["R6", "R6"])

    def test_screen_creates_analytics_event(self) -> None:
        self.project.append("core/domain/src/main/kotlin/domain/Repo.kt",
                            "\nsealed interface AnalyticsEvent {\n    object Opened : AnalyticsEvent\n}\n")
        self.project.write("feature/a/src/main/kotlin/feature/a/AScreen.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.domain.AnalyticsEvent\n\n"
                           "class AScreen(val event: AnalyticsEvent)\n")
        self.assertEqual(self.rules(), ["R4"])

    def test_screen_calls_analytics_but_view_model_may(self) -> None:
        self.project.append("core/domain/src/main/kotlin/domain/Repo.kt",
                            "\ninterface Analytics {\n    fun track(name: String)\n}\n")
        self.project.write("feature/a/src/main/kotlin/feature/a/AViewModel.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.domain.Analytics\n\n"
                           "class AViewModel(val analytics: Analytics)\n")
        self.assertEqual(self.rules(), [])
        self.project.write("feature/a/src/main/kotlin/feature/a/AScreen.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.domain.Analytics\n\n"
                           "class AScreen(val analytics: Analytics)\n")
        self.assertEqual(self.rules(), ["R4"])

    def test_network_must_not_see_storage(self) -> None:
        self.project.write("core/data/src/main/kotlin/network/Api.kt",
                           f"package {PKG}.network\n\nimport androidx.room.Entity\nimport {PKG}.storage.Dao\n\n"
                           "internal class Api(val dao: Dao)\n")
        self.assertEqual(sorted(self.rules()), ["R7", "R7"])

    def test_data_must_not_use_compose(self) -> None:
        self.project.write("core/data/src/main/kotlin/data/Ui.kt",
                           f"package {PKG}.data\n\nimport androidx.compose.runtime.Composable\n\n"
                           "internal class Ui\n")
        self.assertEqual(self.rules(), ["R8"])

    def test_domain_compose_and_room_are_r6(self) -> None:
        # R5 и доменная часть R8 входят в R6: :core:domain – JVM-модуль без androidx
        self.project.write("core/domain/src/main/kotlin/domain/model/Model.kt",
                           f"package {PKG}.domain.model\n\nimport androidx.room.Entity\n"
                           "import androidx.compose.runtime.Immutable\n\nclass Model\n")
        self.assertEqual(self.rules(), ["R6", "R6"])

    def test_module_cycle(self) -> None:
        self.project.append("core/domain/build.gradle.kts",
                            'dependencies {\n    implementation(project(":core:data"))\n}\n')
        found = self.project.violations()
        # Домен зависит от модуля проекта – это и R6, и цикл модулей R9
        self.assertEqual(sorted(v["rule"] for v in found), ["R6", "R9"])
        cycle = next(v for v in found if v["rule"] == "R9")
        self.assertIn(":core:data ↔ :core:domain", cycle["detail"])

    def test_global_mutable_object_and_ui_access(self) -> None:
        self.project.write("core/domain/src/main/kotlin/domain/State.kt",
                           f"package {PKG}.domain\n\nobject State {{\n    var user: String? = null\n}}\n")
        self.project.write("feature/a/src/main/kotlin/feature/a/AScreen.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.domain.State\n\n"
                           "class AScreen {\n    fun logout() {\n        State.user = null\n    }\n}\n")
        self.assertEqual(sorted(self.rules()), ["R10", "R2"])

    def test_top_level_var_and_mutable_value(self) -> None:
        self.project.write("core/domain/src/main/kotlin/domain/State.kt",
                           f"package {PKG}.domain\n\nvar currentUser: String? = null\n\n"
                           "val events = mutableListOf<String>()\n\nval limit = listOf(1)\n")
        self.project.write("feature/a/src/main/kotlin/feature/a/AScreen.kt",
                           f"package {PKG}.feature.a\n\nimport {PKG}.domain.currentUser\n\n"
                           "class AScreen {\n    fun logout() {\n        currentUser = null\n    }\n}\n")
        found = self.project.violations()
        self.assertEqual(sorted(v["rule"] for v in found), ["R10", "R10", "R2"])
        self.assertEqual(sorted(v["detail"].split(":")[0] for v in found if v["rule"] == "R10"),
                         ["верхнеуровневое значение currentUser", "верхнеуровневое значение events"])
        r2 = next(v for v in found if v["rule"] == "R2")
        self.assertEqual(r2["detail"], "write currentUser.currentUser")

    def test_immutable_object_is_allowed(self) -> None:
        self.project.write("core/domain/src/main/kotlin/domain/Rules.kt",
                           f"package {PKG}.domain\n\nobject Rules {{\n    val limit = 3\n}}\n")
        self.assertEqual(self.rules(), [])


class BuildEdgesTest(unittest.TestCase):

    def test_same_package_symbols_only_from_visible_modules(self) -> None:
        # Один пакет в двух модулях: без импорта виден только символ своего или видимого модуля
        root = Path("/project")

        def kt(module: str, rel: str, code: str) -> analyze.KtFile:
            lines = code.splitlines()
            file = analyze.KtFile(path=root / rel, rel=rel, package=f"{PKG}.shared", lines=lines,
                                  code_lines=lines, module=module)
            for no, line in enumerate(lines, start=1):
                m = analyze.DECL_RE.match(line)
                if m:
                    file.decls.append(analyze.Decl(name=m.group("name"), kind=m.group("kind"), line=no,
                                                   private=False, abstract=False, data_like=False))
            return file

        user = kt(":feature:a", "a/User.kt", "class User(val h: Helper, val x: Hidden)")
        helper = kt(":core:domain", "domain/Helper.kt", "class Helper")
        hidden = kt(":feature:b", "b/Hidden.kt", "class Hidden")
        files = [user, helper, hidden]

        edges = analyze.build_edges(files, files, visible={":feature:a": {":core:domain"}})

        self.assertEqual(set(edges["a/User.kt"]), {"domain/Helper.kt"})


class CliTest(unittest.TestCase):

    def test_strict_exit_code_and_outputs(self) -> None:
        project = ProjectFixture()
        self.addCleanup(project.close)
        out = project.root / "out"
        args = ["--root", str(project.root), "--out", str(out), "--strict"]

        with redirect_stdout(io.StringIO()):
            self.assertEqual(analyze.main(args), 0)
        for name in ("metrics.md", "graph.json", "modules.mmd", "files.mmd", "packages.mmd", "layers.mmd",
                     "state.mmd"):
            self.assertTrue((out / name).exists(), name)

        project.append("feature/a/build.gradle.kts", 'dependencies {\n    implementation(project(":feature:b"))\n}\n')
        with redirect_stdout(io.StringIO()):
            self.assertEqual(analyze.main(args), 1)
            self.assertEqual(analyze.main(args[:-1]), 0)


if __name__ == "__main__":
    unittest.main()
