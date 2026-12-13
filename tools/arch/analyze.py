#!/usr/bin/env python3
"""Архитектурный анализ Kotlin-исходников «Городских услуг».

Скрипт находит модули Gradle по settings.gradle.kts, строит граф модулей
по build.gradle.kts, граф зависимостей по файлам и пакетам, считает метрики
связанности, ищет циклы, распространение моделей, записи в глобальное
состояние и нарушения архитектурных правил R1–R10 и R16.

Запуск из корня проекта:
    python3 tools/arch/analyze.py            # отчёт в docs/analysis/generated
    python3 tools/arch/analyze.py --strict   # код возврата 1 при нарушениях правил

Только стандартная библиотека Python 3.10+ (CI – 3.12).
"""

from __future__ import annotations

import argparse
import json
import re
import sys
from collections import defaultdict
from dataclasses import dataclass, field
from pathlib import Path

BASE_PACKAGE = "ru.course.cityservices"
MAIN_SRC = Path("src/main/kotlin")
TEST_SRC = Path("src/test/kotlin")
OUT_DIR = Path("docs/analysis/generated")

APP_MODULE = ":app"
DOMAIN_MODULE = ":core:domain"
DATA_MODULE = ":core:data"
DESIGN_MODULE = ":core:designsystem"
FEATURE_PREFIX = ":feature:"

# Пакеты :core:data для правила R7: сеть не видит Room
NETWORK_PACKAGE = "network"
STORAGE_PACKAGE = "storage"

# Внешние библиотеки, которые считаем инфраструктурой (префикс импорта -> имя)
FRAMEWORKS = [
    ("androidx.compose.runtime", "Compose Runtime"),
    ("androidx.compose", "Compose UI"),
    ("androidx.room", "Room"),
    ("androidx.datastore", "DataStore"),
    ("androidx.lifecycle", "Lifecycle/ViewModel"),
    ("androidx.activity", "Activity"),
    ("androidx.navigation", "Navigation"),
    ("androidx.work", "WorkManager"),
    ("androidx.", "AndroidX"),
    ("android.", "Android SDK"),
    ("kotlinx.coroutines", "Coroutines"),
]
ANDROID_FRAMEWORKS = {name for prefix, name in FRAMEWORKS if prefix.startswith("android")}
COMPOSE_FRAMEWORKS = {"Compose Runtime", "Compose UI"}

# Архитектурные правила для многомодульного проекта (раздел 3 документа этапа 3, ADR-008)
RULES = [
    ("R1", "UI не зависит от :app (графы, сервис-локатор)"),
    ("R2", "UI не читает и не пишет глобальное состояние"),
    ("R3", "UI не зависит от слоя данных :core:data"),
    ("R4", "Экраны не вызывают аналитику напрямую (только ViewModel)"),
    ("R5", "Доменные модели не зависят от фреймворков хранения (входит в R6)"),
    ("R6", ":core:domain не зависит от Android и других модулей"),
    ("R7", "Сеть не отдаёт Room-сущности наружу"),
    ("R8", ":core:data не зависит от Compose (для :core:domain – R6)"),
    ("R9", "Нет циклов между модулями"),
    ("R10", "Нет глобального изменяемого состояния"),
    ("R16", "Модули экранов не зависят друг от друга"),
]
RULE_TITLES = dict(RULES)
# R5 отдельной проверки не имеет: доменные модели лежат в :core:domain, это JVM-модуль,
# и Room, DataStore и Compose (все под androidx) запрещает ему R6

DECL_RE = re.compile(
    r"^(?P<mods>(?:(?:private|internal|public|protected|abstract|open|sealed|data|enum|"
    r"annotation|inline|value|const|lateinit|override)\s+)*)"
    r"(?P<kind>class|interface|object|fun\s+interface|fun|val|var|typealias)\s+"
    r"(?:<[^>]*>\s*)?(?:[\w.]+\.)?(?P<name>\w+)"
)
MEMBER_RE = re.compile(r"^\s+(?:(?:private|internal|public|protected|override|open|abstract|suspend|"
                       r"const|lateinit|inline)\s+)*(?P<kind>fun|val|var)\s+(?:<[^>]*>\s*)?"
                       r"(?:[\w.]+\.)?(?P<name>\w+)")
IMPORT_RE = re.compile(r"^import\s+([\w.]+)(?:\.\*)?(?:\s+as\s+\w+)?\s*$")
PACKAGE_RE = re.compile(r"^package\s+([\w.]+)")

# include(":a", ":b") в settings.gradle.kts
INCLUDE_RE = re.compile(r"\binclude\s*\(([^)]*)\)")
# implementation(project(":core:domain")) и implementation(project(path = ":core:domain"))
PROJECT_DEP_RE = re.compile(
    r"\b(?P<conf>\w+)\s*\(\s*project\s*\(\s*(?:path\s*=\s*)?\"(?P<path>:[\w:.-]+)\"\s*\)\s*\)")


@dataclass
class Decl:
    name: str
    kind: str
    line: int
    private: bool
    abstract: bool
    data_like: bool


@dataclass
class KtFile:
    path: Path
    rel: str
    package: str
    lines: list[str]
    code_lines: list[str]  # без комментариев
    module: str
    imports: list[tuple[str, int]] = field(default_factory=list)
    decls: list[Decl] = field(default_factory=list)
    members: list[Decl] = field(default_factory=list)
    is_test: bool = False

    @property
    def name(self) -> str:
        return self.path.stem

    @property
    def short_pkg(self) -> str:
        return short_package(self.package)


@dataclass
class Module:
    path: str  # ":feature:catalog"
    dir: Path  # относительно корня
    deps: list[tuple[str, str]] = field(default_factory=list)  # (конфигурация, модуль)

    @property
    def main_deps(self) -> set[str]:
        """Зависимости основного кода (без test* и androidTest*)."""
        return {m for conf, m in self.deps if not conf.lower().startswith(("test", "androidtest"))}


def short_package(package: str) -> str:
    if package == BASE_PACKAGE:
        return "app"
    return package.removeprefix(BASE_PACKAGE + ".")


def top_package(kt: "KtFile") -> str:
    """Первая часть короткого пакета: network.dto -> network."""
    return kt.short_pkg.split(".")[0]


def is_feature(module: str) -> bool:
    return module.startswith(FEATURE_PREFIX)


def is_ui(module: str) -> bool:
    """UI – модули экранов и дизайн-система."""
    return is_feature(module) or module == DESIGN_MODULE


def module_layer(module: str) -> str:
    if module == APP_MODULE:
        return "app"
    if module == DOMAIN_MODULE:
        return "domain"
    if module == DATA_MODULE:
        return "data"
    if is_ui(module):
        return "ui"
    return "other"


def strip_comments(text: str) -> str:
    """Убирает // и /* */ комментарии, строковые и символьные литералы оставляет.

    Понимает обычные строки, сырые строки в тройных кавычках (без экранирования)
    и символьные литералы вроде '"' и '\\'': кавычка внутри них не начинает строку.
    """
    out = []
    i, n = 0, len(text)
    mode = ""  # "", "line", "block", "str", "raw", "char"
    while i < n:
        c = text[i]
        nxt = text[i + 1] if i + 1 < n else ""
        if mode == "line":
            if c == "\n":
                mode = ""
                out.append(c)
        elif mode == "block":
            if c == "*" and nxt == "/":
                mode = ""
                i += 1
            elif c == "\n":
                out.append(c)
        elif mode in ("str", "char"):
            out.append(c)
            if c == "\\":
                out.append(nxt)
                i += 1
            elif (mode == "str" and c == '"') or (mode == "char" and c == "'"):
                mode = ""
        elif mode == "raw":
            if text.startswith('"""', i):
                # Кавычки перед закрывающими """ входят в строку: """a"""" – строка 'a"'
                while text.startswith('""""', i):
                    out.append('"')
                    i += 1
                out.append('"""')
                mode = ""
                i += 2
            else:
                out.append(c)
        else:
            if c == "/" and nxt == "/":
                mode = "line"
                i += 1
            elif c == "/" and nxt == "*":
                mode = "block"
                i += 1
            elif text.startswith('"""', i):
                mode = "raw"
                out.append('"""')
                i += 2
            else:
                if c == '"':
                    mode = "str"
                elif c == "'":
                    mode = "char"
                out.append(c)
        i += 1
    return "".join(out)


# ---------------------------------------------------------------- Gradle

def parse_settings(text: str) -> list[str]:
    """Пути модулей из include(...) в settings.gradle.kts."""
    modules = []
    for m in INCLUDE_RE.finditer(strip_comments(text)):
        for path in re.findall(r"\"([^\"]+)\"", m.group(1)):
            path = path if path.startswith(":") else ":" + path
            if path not in modules:
                modules.append(path)
    return modules


def parse_dependencies(text: str) -> list[tuple[str, str]]:
    """Зависимости от модулей проекта: [(конфигурация, ":модуль")]."""
    code = strip_comments(text)
    return [(m.group("conf"), m.group("path")) for m in PROJECT_DEP_RE.finditer(code)]


def load_modules(root: Path) -> dict[str, Module]:
    settings = root / "settings.gradle.kts"
    if not settings.exists():
        raise FileNotFoundError(f"{settings}: нет settings.gradle.kts – запустите анализ из корня проекта")
    paths = parse_settings(settings.read_text(encoding="utf-8"))
    modules = {}
    for path in paths:
        rel_dir = Path(*path.strip(":").split(":"))
        build = root / rel_dir / "build.gradle.kts"
        deps = parse_dependencies(build.read_text(encoding="utf-8")) if build.exists() else []
        modules[path] = Module(path=path, dir=rel_dir, deps=deps)
    return modules


def closure(start: str, adj: dict[str, set[str]]) -> set[str]:
    seen, todo = set(), [start]
    while todo:
        v = todo.pop()
        for w in adj.get(v, ()):
            if w not in seen and w != start:
                seen.add(w)
                todo.append(w)
    return seen


# ---------------------------------------------------------------- исходники

def parse_file(path: Path, root: Path, is_test: bool, module: str) -> KtFile:
    text = path.read_text(encoding="utf-8")
    code = strip_comments(text)
    lines = text.splitlines()
    code_lines = code.splitlines()
    package = ""
    for line in code_lines:
        m = PACKAGE_RE.match(line)
        if m:
            package = m.group(1)
            break
    kt = KtFile(path=path, rel=path.relative_to(root).as_posix(), package=package,
                lines=lines, code_lines=code_lines, module=module, is_test=is_test)

    for no, line in enumerate(code_lines, start=1):
        m = IMPORT_RE.match(line)
        if m:
            kt.imports.append((m.group(1), no))
            continue
        m = DECL_RE.match(line)
        if m:
            mods = m.group("mods")
            kind = " ".join(m.group("kind").split())
            kt.decls.append(Decl(
                name=m.group("name"), kind=kind, line=no,
                private="private" in mods,
                abstract=kind in ("interface", "fun interface") or "abstract" in mods or "sealed" in mods,
                data_like=kind == "class" and ("data" in mods or "enum" in mods),
            ))
            continue
        m = MEMBER_RE.match(line)
        if m and "private" not in line.split(m.group("kind"))[0]:
            kt.members.append(Decl(name=m.group("name"), kind=m.group("kind"), line=no,
                                   private=False, abstract=False, data_like=False))
    return kt


def load_files(root: Path, modules: dict[str, Module]) -> tuple[list[KtFile], list[KtFile]]:
    main, test = [], []
    for mod in modules.values():
        main += [parse_file(p, root, False, mod.path) for p in sorted((root / mod.dir / MAIN_SRC).rglob("*.kt"))]
        test += [parse_file(p, root, True, mod.path) for p in sorted((root / mod.dir / TEST_SRC).rglob("*.kt"))]
    return main, test


def word_lines(kt: KtFile, symbol: str) -> list[int]:
    """Строки файла (кроме import/package), где символ встречается как слово."""
    pattern = re.compile(rf"\b{re.escape(symbol)}\b")
    result = []
    for no, line in enumerate(kt.code_lines, start=1):
        if line.startswith(("import ", "package ")):
            continue
        if pattern.search(line):
            result.append(no)
    return result


@dataclass
class Edge:
    symbols: set[str] = field(default_factory=set)
    lines: set[int] = field(default_factory=set)


def build_symbol_table(files: list[KtFile]) -> dict[str, KtFile]:
    """FQN верхнеуровневого символа -> файл, где он объявлен."""
    table = {}
    for kt in files:
        for d in kt.decls:
            if not d.private:
                table[f"{kt.package}.{d.name}"] = kt
    return table


def build_edges(files: list[KtFile], targets: list[KtFile],
                visible: dict[str, set[str]]) -> dict[str, dict[str, Edge]]:
    """Рёбра файл -> файл. Источник: импорты и использования символов того же пакета.

    visible – какие модули видит модуль-источник. Символы того же пакета
    без импорта берутся только из своего модуля и видимых модулей.
    """
    table = build_symbol_table(targets)
    by_pkg = defaultdict(list)
    for kt in targets:
        by_pkg[kt.package].append(kt)

    edges: dict[str, dict[str, Edge]] = defaultdict(dict)
    for kt in files:
        # 1. Явные импорты (в том числе запрещённые: их ищут правила)
        for fqn, _ in kt.imports:
            target = table.get(fqn)
            if target is None or target is kt:
                continue
            symbol = fqn.rsplit(".", 1)[1]
            e = edges[kt.rel].setdefault(target.rel, Edge())
            e.symbols.add(symbol)
            e.lines.update(word_lines(kt, symbol))
        # 2. Тот же пакет – Kotlin не требует импорта
        seen_modules = {kt.module} | visible.get(kt.module, set())
        for other in by_pkg.get(kt.package, []):
            if other is kt or other.module not in seen_modules:
                continue
            for d in other.decls:
                if d.private:
                    continue
                used = word_lines(kt, d.name)
                if used:
                    e = edges[kt.rel].setdefault(other.rel, Edge())
                    e.symbols.add(d.name)
                    e.lines.update(used)
    return edges


def framework_deps(kt: KtFile) -> dict[str, list[int]]:
    found: dict[str, list[int]] = defaultdict(list)
    for fqn, no in kt.imports:
        if fqn.startswith(BASE_PACKAGE):
            continue
        for prefix, name in FRAMEWORKS:
            if fqn.startswith(prefix):
                found[name].append(no)
                break
    return found


def tarjan(nodes: list[str], adj: dict[str, set[str]]) -> list[list[str]]:
    """Сильно связные компоненты размером > 1 (или с петлёй)."""
    index, low, stack, on_stack = {}, {}, [], set()
    result, counter = [], [0]

    def visit(v: str) -> None:
        index[v] = low[v] = counter[0]
        counter[0] += 1
        stack.append(v)
        on_stack.add(v)
        for w in adj.get(v, ()):
            if w not in index:
                visit(w)
                low[v] = min(low[v], low[w])
            elif w in on_stack:
                low[v] = min(low[v], index[w])
        if low[v] == index[v]:
            comp = []
            while True:
                w = stack.pop()
                on_stack.discard(w)
                comp.append(w)
                if w == v:
                    break
            if len(comp) > 1 or v in adj.get(v, ()):
                result.append(sorted(comp))

    for v in nodes:
        if v not in index:
            visit(v)
    return result


def global_state_objects(files: list[KtFile]) -> dict[str, KtFile]:
    """object-синглтоны с изменяемым состоянием (var или mutable-коллекции)."""
    result = {}
    for kt in files:
        for i, d in enumerate(kt.decls):
            if d.kind != "object" or d.private:
                continue
            # Тело объекта – до следующего верхнеуровневого объявления
            end = kt.decls[i + 1].line - 1 if i + 1 < len(kt.decls) else len(kt.code_lines)
            body = "\n".join(kt.code_lines[d.line - 1:end])
            if re.search(r"^\s+(?:(?:private|internal|public)\s+)?(?:lateinit\s+)?var\s|mutableStateListOf|"
                         r"mutableListOf|mutableMapOf|mutableSetOf|MutableStateFlow|MutableSharedFlow|"
                         r"\bvar\s+\w+\s+by\s+mutable", body, re.M):
                result[d.name] = kt
    return result


MUTABLE_INIT_RE = re.compile(r"=\s*(?:mutableListOf|mutableMapOf|mutableSetOf|mutableStateListOf|mutableStateMapOf|"
                             r"mutableStateOf|MutableStateFlow|MutableSharedFlow|ArrayList|HashMap|HashSet)\b"
                             r"|\bby\s+mutableStateOf\b")


def global_state_values(files: list[KtFile]) -> dict[str, KtFile]:
    """Верхнеуровневые var и val с изменяемым значением (mutableListOf, MutableStateFlow и т.п.).

    private тоже считается: это одно состояние на весь процесс, хоть и видное одному файлу
    """
    result = {}
    for kt in files:
        for d in kt.decls:
            if d.kind == "var" or (d.kind == "val" and MUTABLE_INIT_RE.search(kt.code_lines[d.line - 1])):
                result[d.name] = kt
    return result


def value_access(files: list[KtFile], values: dict[str, KtFile]) -> list[dict]:
    """Места чтения и записи верхнеуровневых изменяемых значений из других файлов."""
    rows = []
    for name, owner in values.items():
        write_re = re.compile(rf"\b{name}\s*(?:=(?!=)|\+=|-=)|\b{name}\.(?:value\s*=(?!=)|"
                              rf"(?:add|addAll|remove|removeAt|clear|set|put|emit|tryEmit)\()")
        read_re = re.compile(rf"\b{name}\b")
        for kt in files:
            if kt is owner:
                continue
            for no, line in enumerate(kt.code_lines, start=1):
                if line.startswith(("import ", "package ")):
                    continue
                kind = "write" if write_re.search(line) else "read" if read_re.search(line) else None
                if kind:
                    rows.append({"object": name, "file": kt.rel, "line": no, "access": kind, "member": name})
    return rows


def state_access(files: list[KtFile], objects: dict[str, KtFile]) -> list[dict]:
    """Места чтения и записи полей глобальных объектов."""
    rows = []
    for name, owner in objects.items():
        member_funs = {m.name for m in owner.members if m.kind == "fun"}
        write_re = re.compile(rf"\b{name}\.(\w+)\s*(?:=(?!=)|\+=|-=)|\b{name}\.(\w+)\.(add|addAll|remove|removeAt|clear|set)\(")
        call_re = re.compile(rf"\b{name}\.(\w+)\s*\(")
        read_re = re.compile(rf"\b{name}\.(\w+)")
        for kt in files:
            if kt is owner:
                continue
            for no, line in enumerate(kt.code_lines, start=1):
                if line.startswith("import "):
                    continue
                kinds = set()
                for m in write_re.finditer(line):
                    kinds.add(("write", m.group(1) or m.group(2)))
                for m in call_re.finditer(line):
                    if m.group(1) in member_funs:
                        kinds.add(("call", m.group(1)))
                if not kinds:
                    for m in read_re.finditer(line):
                        kinds.add(("read", m.group(1)))
                for kind, member in sorted(kinds):
                    rows.append({"object": name, "file": kt.rel, "line": no, "access": kind, "member": member})
    return rows


def unused_candidates(root: Path, modules: dict[str, Module], main: list[KtFile], test: list[KtFile]) -> list[dict]:
    """Объявления, имя которых больше нигде не встречается (эвристика по имени).

    Пропускает классы из AndroidManifest.xml и аннотированные члены
    (@TypeConverter, @Query и т.п.): их вызывает фреймворк.
    """
    manifest_text = ""
    for mod in modules.values():
        manifest = root / mod.dir / "src/main/AndroidManifest.xml"
        if manifest.exists():
            manifest_text += manifest.read_text(encoding="utf-8")
    rows = []
    for kt in main:
        for d in kt.decls + kt.members:
            if d.private or re.search(rf'android:name="[\w.]*\.{d.name}"', manifest_text):
                continue
            prev = kt.code_lines[d.line - 2].strip() if d.line >= 2 else ""
            if prev.startswith("@") or kt.code_lines[d.line - 1].lstrip().startswith(("override", "@")):
                continue
            main_uses = sum(len([n for n in word_lines(f, d.name) if not (f is kt and n == d.line)])
                            for f in main)
            if main_uses:
                continue
            test_uses = sum(len(word_lines(f, d.name)) for f in test)
            rows.append({"symbol": d.name, "kind": d.kind, "file": kt.rel, "line": d.line,
                         "used_in_tests": test_uses > 0})
    return rows


def mermaid_id(text: str) -> str:
    """ID узла Mermaid. Для пути к .kt-файлу – имя файла без расширения."""
    if text.endswith(".kt"):
        text = Path(text).stem
    return re.sub(r"\W", "_", text)


# ---------------------------------------------------------------- правила

def violation(rule: str, file: str, lines: list[int] | set[int], detail: str) -> dict:
    return {"rule": rule, "title": RULE_TITLES[rule], "file": file, "lines": sorted(lines), "detail": detail}


def check_rules(modules: dict[str, Module], main: list[KtFile], edges: dict[str, dict[str, Edge]],
                module_cycles: list[list[str]], objects: dict[str, KtFile], values: dict[str, KtFile],
                access: list[dict]) -> list[dict]:
    by_rel = {kt.rel: kt for kt in main}
    out: list[dict] = []

    def build_file(mod: str) -> str:
        return (modules[mod].dir / "build.gradle.kts").as_posix()

    # --- граф модулей Gradle
    for mod in modules.values():
        for dep in sorted(mod.main_deps):
            if is_ui(mod.path) and dep == APP_MODULE:
                out.append(violation("R1", build_file(mod.path), [], f"{mod.path} → {dep}"))
            if is_ui(mod.path) and dep == DATA_MODULE:
                out.append(violation("R3", build_file(mod.path), [], f"{mod.path} → {dep}"))
            if mod.path == DOMAIN_MODULE:
                out.append(violation("R6", build_file(mod.path), [], f"{mod.path} → {dep}"))
            if is_feature(mod.path) and is_feature(dep) and dep != mod.path:
                out.append(violation("R16", build_file(mod.path), [], f"{mod.path} → {dep}"))

    # --- зависимости кода между файлами
    for src, dsts in edges.items():
        kt = by_rel[src]
        for dst, e in dsts.items():
            target = by_rel[dst]
            detail = f"→ {target.module} {target.short_pkg}: {', '.join(sorted(e.symbols))}"
            if is_ui(kt.module) and target.module == APP_MODULE:
                out.append(violation("R1", src, e.lines, detail))
            if is_ui(kt.module) and target.module == DATA_MODULE:
                out.append(violation("R3", src, e.lines, detail))
            if kt.module == DOMAIN_MODULE and target.module != DOMAIN_MODULE:
                out.append(violation("R6", src, e.lines, detail))
            if is_feature(kt.module) and is_feature(target.module) and target.module != kt.module:
                out.append(violation("R16", src, e.lines, detail))
            # R4: в модулях экранов аналитику вызывает только ViewModel
            if is_ui(kt.module) and not kt.name.endswith("ViewModel") and \
                    {"Analytics", "AnalyticsEvent"} & e.symbols:
                out.append(violation("R4", src, e.lines, detail))
            # R7: сеть не видит сущности Room
            if top_package(kt) == NETWORK_PACKAGE and top_package(target) == STORAGE_PACKAGE:
                out.append(violation("R7", src, e.lines, detail))

    # --- зависимости от фреймворков
    for kt in main:
        fw = framework_deps(kt)
        for name, lines in fw.items():
            if kt.module == DOMAIN_MODULE and name in ANDROID_FRAMEWORKS:
                out.append(violation("R6", kt.rel, lines, f"→ {name}"))
            if top_package(kt) == NETWORK_PACKAGE and name == "Room":
                out.append(violation("R7", kt.rel, lines, f"→ {name}"))
            if kt.module == DATA_MODULE and name in COMPOSE_FRAMEWORKS:
                out.append(violation("R8", kt.rel, lines, f"→ {name}"))

    # --- R2: UI и глобальное состояние
    for row in access:
        kt = by_rel[row["file"]]
        if is_ui(kt.module):
            out.append(violation("R2", row["file"], [row["line"]], f"{row['access']} {row['object']}.{row['member']}"))

    # --- R9: циклы
    for cyc in module_cycles:
        out.append(violation("R9", "-", [], "модули: " + " ↔ ".join(cyc)))
    # Циклы пакетов – только в отчёте: внутри модуля они не нарушают границ (модуль – единица
    # сборки), а цикл пакетов разных модулей невозможен без цикла модулей

    # --- R10: глобальные изменяемые объекты и верхнеуровневые значения
    for name, owner in {**objects, **values}.items():
        rows = [r for r in access if r["object"] == name]
        writers = sorted({Path(r["file"]).stem for r in rows if r["access"] == "write"})
        callers = sorted({Path(r["file"]).stem for r in rows if r["access"] == "call"})
        readers = sorted({Path(r["file"]).stem for r in rows if r["access"] == "read"})
        kind = "верхнеуровневое значение" if name in values else "object"
        out.append(violation("R10", owner.rel, [],
                             f"{kind} {name}: пишут {writers or '–'}, вызывают методы {callers or '–'}, "
                             f"читают {readers or '–'}"))

    # Одно нарушение – одна строка: убираем дубли
    unique = {(v["rule"], v["file"], tuple(v["lines"]), v["detail"]): v for v in out}
    return sorted(unique.values(), key=lambda v: (int(v["rule"][1:]), v["file"], v["detail"]))


# ---------------------------------------------------------------- анализ

def reverse(adj: dict[str, set[str]]) -> dict[str, set[str]]:
    radj: dict[str, set[str]] = defaultdict(set)
    for src, dsts in adj.items():
        for dst in dsts:
            radj[dst].add(src)
    return radj


def module_graph(modules: dict[str, Module]) -> tuple[dict[str, set[str]], dict[str, set[str]]]:
    """Граф модулей по объявленным зависимостям основного кода и обратный граф."""
    mod_adj = {m.path: {d for d in m.main_deps if d in modules} for m in modules.values()}
    return mod_adj, reverse(mod_adj)


def file_metrics_of(main: list[KtFile], adj: dict[str, set[str]], radj: dict[str, set[str]]) -> list[dict]:
    rows = []
    for kt in main:
        fan_out = len(adj.get(kt.rel, ()))
        fan_in = len(radj.get(kt.rel, ()))
        impact = closure(kt.rel, radj)
        rows.append({
            "file": kt.rel, "name": kt.name, "module": kt.module, "package": kt.short_pkg,
            "fan_in": fan_in, "fan_out": fan_out,
            "instability": round(fan_out / (fan_in + fan_out), 2) if fan_in + fan_out else 0.0,
            "transitive_dependents": len(impact),
            "impact_share": round(len(impact) / (len(main) - 1), 2) if len(main) > 1 else 0.0,
            "loc": len([ln for ln in kt.lines if ln.strip()]),
        })
    return rows


def grouped_edges(edges: dict[str, dict[str, Edge]], group: dict[str, str]) -> dict[str, dict[str, set[str]]]:
    """Рёбра между группами файлов (модулями или пакетами) с символами; рёбра внутри группы не входят."""
    out: dict[str, dict[str, set[str]]] = defaultdict(lambda: defaultdict(set))
    for src, dsts in edges.items():
        for dst, e in dsts.items():
            gs, gd = group[src], group[dst]
            if gs != gd:
                out[gs][gd].update(e.symbols)
    return out


def module_metrics_of(modules: dict[str, Module], main: list[KtFile], mod_adj: dict[str, set[str]],
                      mod_radj: dict[str, set[str]], file_metrics: list[dict]) -> list[dict]:
    rows = []
    for m in modules.values():
        ce, ca = len(mod_adj.get(m.path, ())), len(mod_radj.get(m.path, ()))
        files_in = [kt for kt in main if kt.module == m.path]
        rows.append({
            "module": m.path, "layer": module_layer(m.path), "dir": m.dir.as_posix(),
            "files": len(files_in), "loc": sum(f["loc"] for f in file_metrics if f["module"] == m.path),
            "Ca": ca, "Ce": ce, "I": round(ce / (ca + ce), 2) if ca + ce else 0.0,
            "dependencies": [{"to": d, "configuration": c} for c, d in m.deps],
        })
    return rows


def package_metrics_of(main: list[KtFile], packages: list[str], pkg_adj: dict[str, set[str]]) -> list[dict]:
    pkg_radj = reverse(pkg_adj)
    pkg_module: dict[str, str] = {}
    for kt in main:
        pkg_module.setdefault(kt.short_pkg, kt.module)

    rows = []
    for p in packages:
        files_in = [kt for kt in main if kt.short_pkg == p]
        decls = [d for kt in files_in for d in kt.decls if not d.private and d.kind not in ("fun", "val", "var")]
        abstract = sum(d.abstract for d in decls)
        ce, ca = len(pkg_adj.get(p, ())), len(pkg_radj.get(p, ()))
        i = ce / (ca + ce) if ca + ce else 0.0
        a = abstract / len(decls) if decls else 0.0
        fw = defaultdict(set)
        for kt in files_in:
            for name in framework_deps(kt):
                fw[name].add(kt.name)
        rows.append({
            "package": p, "module": pkg_module[p], "layer": module_layer(pkg_module[p]), "files": len(files_in),
            "types": len(decls), "abstract": abstract,
            "Ca": ca, "Ce": ce, "I": round(i, 2), "A": round(a, 2), "D": round(abs(a + i - 1), 2),
            "frameworks": {k: sorted(v) for k, v in sorted(fw.items())},
        })
    return rows


def layer_graph(mod_adj: dict[str, set[str]], code_mod_edges: dict[str, dict[str, set[str]]]) -> dict[str, set[str]]:
    """Граф слоёв: объявленные зависимости модулей и зависимости кода между модулями."""
    layer_edges: dict[str, set[str]] = defaultdict(set)
    for graph in (mod_adj, code_mod_edges):
        for ms, ds in graph.items():
            for md in ds:
                ls, ld = module_layer(ms), module_layer(md)
                if ls != ld:
                    layer_edges[ls].add(ld)
    return layer_edges


def symbol_users(main: list[KtFile], edges: dict[str, dict[str, Edge]], radj: dict[str, set[str]],
                 by_rel: dict[str, KtFile]) -> list[dict]:
    """Прямые и транзитивные пользователи открытых символов."""
    rows = []
    for kt in main:
        for d in kt.decls:
            if d.private:
                continue
            users = sorted(src for src, dsts in edges.items()
                           if kt.rel in dsts and d.name in dsts[kt.rel].symbols)
            if not users:
                continue
            transitive = set(users)
            for u in users:
                transitive |= closure(u, radj)
            rows.append({
                "symbol": d.name, "kind": d.kind, "file": kt.rel,
                "direct_users": len(users), "direct_modules": len({by_rel[u].module for u in users}),
                "direct_packages": len({by_rel[u].short_pkg for u in users}),
                "transitive_users": len(transitive),
                "users": [by_rel[u].name for u in users],
            })
    rows.sort(key=lambda r: (-r["transitive_users"], -r["direct_users"]))
    return rows


def model_spread(main: list[KtFile], edges: dict[str, dict[str, Edge]], by_rel: dict[str, KtFile]) -> list[dict]:
    """Распространение моделей данных (data class / enum) по модулям."""
    models = []
    for kt in main:
        for d in kt.decls:
            if d.data_like and not d.private:
                by_mod = defaultdict(list)
                for src, dsts in edges.items():
                    e = dsts.get(kt.rel)
                    if e and d.name in e.symbols:
                        by_mod[by_rel[src].module].append(by_rel[src].name)
                models.append({"model": d.name, "declared_in": kt.module, "package": kt.short_pkg,
                               "modules": {k: sorted(v) for k, v in sorted(by_mod.items())}})
    return models


def ui_infra_deps(edges: dict[str, dict[str, Edge]], by_rel: dict[str, KtFile]) -> list[dict]:
    """Зависимости UI от инфраструктуры (:app и :core:data)."""
    rows = []
    for src, dsts in edges.items():
        if not is_ui(by_rel[src].module):
            continue
        for dst, e in dsts.items():
            if by_rel[dst].module in (APP_MODULE, DATA_MODULE):
                rows.append({"file": src, "target": dst, "symbols": sorted(e.symbols), "lines": sorted(e.lines)})
    return rows


def analyze(root: Path) -> dict:
    modules = load_modules(root)
    main, test = load_files(root, modules)
    by_rel = {kt.rel: kt for kt in main}

    mod_adj, mod_radj = module_graph(modules)
    module_cycles = tarjan(sorted(modules), mod_adj)
    visible = {m: closure(m, mod_adj) for m in modules}
    test_visible = {m: visible[m] | {d for _, d in modules[m].deps if d in modules} for m in modules}
    edges = build_edges(main, main, visible)
    test_edges = build_edges(test, main, test_visible)

    adj = {src: set(dst) for src, dst in edges.items()}
    radj = reverse(adj)
    file_metrics = file_metrics_of(main, adj, radj)

    code_mod_edges = grouped_edges(edges, {kt.rel: kt.module for kt in main})
    module_metrics = module_metrics_of(modules, main, mod_adj, mod_radj, file_metrics)

    pkg_of = {kt.rel: kt.short_pkg for kt in main}
    pkg_edges = grouped_edges(edges, pkg_of)
    packages = sorted({kt.short_pkg for kt in main})
    pkg_adj = {p: set(d) for p, d in pkg_edges.items()}
    pkg_metrics = package_metrics_of(main, packages, pkg_adj)

    layer_edges = layer_graph(mod_adj, code_mod_edges)

    cycles = {
        "modules": module_cycles,
        "files": tarjan([kt.rel for kt in main], adj),
        "packages": tarjan(packages, pkg_adj),
        "layers": tarjan(sorted({module_layer(m) for m in modules}), layer_edges),
    }

    objects = global_state_objects(main)
    values = global_state_values(main)
    access = state_access(main, objects) + value_access(main, values)

    violations = check_rules(modules, main, edges, module_cycles, objects, values, access)

    return {
        "modules": module_metrics,
        "module_edges": [{"from": m.path, "to": d, "configuration": c} for m in modules.values() for c, d in m.deps],
        "module_code_edges": [{"from": s, "to": d, "symbols": sorted(sym)}
                              for s, ds in sorted(code_mod_edges.items()) for d, sym in sorted(ds.items())],
        "files": file_metrics,
        "file_edges": [{"from": s, "to": d, "symbols": sorted(e.symbols), "lines": sorted(e.lines)}
                       for s, ds in sorted(edges.items()) for d, e in sorted(ds.items())],
        "test_edges": [{"from": s, "to": d, "symbols": sorted(e.symbols)}
                       for s, ds in sorted(test_edges.items()) for d, e in sorted(ds.items())],
        "packages": pkg_metrics,
        "package_edges": [{"from": s, "to": d, "symbols": sorted(sym)}
                          for s, ds in sorted(pkg_edges.items()) for d, sym in sorted(ds.items())],
        "layer_edges": [{"from": s, "to": d} for s, ds in sorted(layer_edges.items()) for d in sorted(ds)],
        "cycles": cycles,
        "symbols": symbol_users(main, edges, radj, by_rel),
        "models": model_spread(main, edges, by_rel),
        "global_state": {"objects": {k: v.rel for k, v in {**objects, **values}.items()}, "access": access},
        "ui_infra": ui_infra_deps(edges, by_rel),
        "unused": unused_candidates(root, modules, main, test),
        "violations": violations,
        "_names": {kt.rel: kt.name for kt in main},
        "_pkg": pkg_of,
        "_module": {kt.rel: kt.module for kt in main},
    }


# ---------------------------------------------------------------- вывод

def mermaid_modules(r: dict) -> str:
    out = ["flowchart TD"]
    for m in r["modules"]:
        label = f'{m["module"]}<br/>файлов={m["files"]} Ca={m["Ca"]} Ce={m["Ce"]} I={m["I"]}'
        out.append(f'  {mermaid_id(m["module"])}["{label}"]')
    for e in r["module_edges"]:
        if e["configuration"].lower().startswith(("test", "androidtest")):
            continue
        arrow = "==>" if e["configuration"] == "api" else "-->"
        out.append(f'  {mermaid_id(e["from"])} {arrow} {mermaid_id(e["to"])}')
    bad = {v["file"] for v in r["violations"] if v["file"].endswith("build.gradle.kts")}
    out.append("  classDef bad fill:#fde2e1,stroke:#b42318,color:#000")
    for m in r["modules"]:
        if f'{m["dir"]}/build.gradle.kts' in bad:
            out.append(f"  class {mermaid_id(m['module'])} bad")
    return "\n".join(out)


def mermaid_files(r: dict) -> str:
    names, module_of = r["_names"], r["_module"]
    hot_in = {f["file"] for f in r["files"] if f["fan_in"] >= 5}
    hot_out = {f["file"] for f in r["files"] if f["fan_out"] >= 6}
    state = set(r["global_state"]["objects"].values())
    out = ["flowchart LR"]
    for mod in sorted(set(module_of.values())):
        out.append(f'  subgraph {mermaid_id("mod_" + mod)}["{mod}"]')
        for rel, m in sorted(module_of.items()):
            if m == mod:
                out.append(f'    {mermaid_id(rel)}["{names[rel]}"]')
        out.append("  end")
    for e in r["file_edges"]:
        out.append(f'  {mermaid_id(e["from"])} --> {mermaid_id(e["to"])}')
    out.append("  classDef hubIn fill:#fde2e1,stroke:#b42318,color:#000")
    out.append("  classDef hubOut fill:#fef0c7,stroke:#b54708,color:#000")
    out.append("  classDef state fill:#e9d7fe,stroke:#6941c6,color:#000")
    for rel in sorted(hot_out):
        out.append(f"  class {mermaid_id(rel)} hubOut")
    for rel in sorted(hot_in - hot_out):
        out.append(f"  class {mermaid_id(rel)} hubIn")
    for rel in sorted(state - hot_in - hot_out):
        out.append(f"  class {mermaid_id(rel)} state")
    return "\n".join(out)


def mermaid_packages(r: dict) -> str:
    cyc = {p for c in r["cycles"]["packages"] for p in c}
    out = ["flowchart TD"]
    for p in r["packages"]:
        label = f'{p["package"]}<br/>Ca={p["Ca"]} Ce={p["Ce"]} I={p["I"]}'
        out.append(f'  {mermaid_id(p["package"])}["{label}"]')
    for e in r["package_edges"]:
        out.append(f'  {mermaid_id(e["from"])} -->|{len(e["symbols"])}| {mermaid_id(e["to"])}')
    out.append("  classDef cyc fill:#fde2e1,stroke:#b42318,color:#000")
    for p in sorted(cyc):
        out.append(f"  class {mermaid_id(p)} cyc")
    return "\n".join(out)


def mermaid_layers(r: dict) -> str:
    out = ["flowchart TD"]
    for e in r["layer_edges"]:
        out.append(f'  {e["from"]} --> {e["to"]}')
    return "\n".join(out)


def mermaid_state(r: dict) -> str:
    names = r["_names"]
    out = ["flowchart LR"]
    agg: dict[tuple[str, str, str], set[str]] = defaultdict(set)
    for a in r["global_state"]["access"]:
        agg[(a["file"], a["object"], a["access"])].add(a["member"])
    for obj in r["global_state"]["objects"]:
        out.append(f'  {mermaid_id("obj_" + obj)}[("{obj}")]')
    for (rel, obj, kind), members in sorted(agg.items()):
        node, target = mermaid_id(rel), mermaid_id("obj_" + obj)
        out.append(f'  {node}["{names[rel]}"]')
        label = ", ".join(sorted(members))
        if kind == "read":
            out.append(f'  {target} -.->|"{label}"| {node}')
        else:
            out.append(f'  {node} ==>|"{label}"| {target}')
    return "\n".join(out)


def md_table(header: list[str], rows: list[list]) -> str:
    out = ["| " + " | ".join(header) + " |", "|" + "|".join("---" for _ in header) + "|"]
    out += ["| " + " | ".join(str(c) for c in row) + " |" for row in rows]
    return "\n".join(out)


def link(rel: str, line: int | None = None) -> str:
    name = Path(rel).name
    target = f"../../../{rel}" + (f"#L{line}" if line else "")
    return f"[{name}{':' + str(line) if line else ''}]({target})"


def lines_str(lines: list[int], limit: int = 8) -> str:
    s = ", ".join(map(str, lines[:limit]))
    return s + (" …" if len(lines) > limit else "")


def render_markdown(r: dict) -> str:
    names = r["_names"]
    parts = ["# Результаты анализа (сгенерировано)",
             "",
             "Файл создаёт `tools/arch/analyze.py`. Не редактируйте его вручную.",
             ""]

    parts += ["## Граф модулей", "", "```mermaid", mermaid_modules(r), "```", "",
              "Граф построен по `build.gradle.kts`. Жирная стрелка – `api`, обычная – `implementation`. "
              "Красный – модуль с запрещённой зависимостью.", ""]
    parts += ["## Метрики модулей", "",
              "Ca – сколько модулей зависят от модуля, Ce – от скольких модулей зависит он, I = Ce/(Ca+Ce).", "",
              md_table(["Модуль", "Слой", "Файлов", "Строк", "Ca", "Ce", "I", "Зависит от"],
                       [[f"`{m['module']}`", m["layer"], m["files"], m["loc"], m["Ca"], m["Ce"], m["I"],
                         ", ".join(f"`{d['to']}` ({d['configuration']})" for d in m["dependencies"]) or "–"]
                        for m in r["modules"]]), ""]
    parts += ["## Код между модулями", "",
              "Какие символы модуль-источник берёт из модуля-цели (по импортам).", "",
              md_table(["Из", "В", "Символов", "Символы"],
                       [[f"`{e['from']}`", f"`{e['to']}`", len(e["symbols"]), ", ".join(e["symbols"][:12]) +
                         (" …" if len(e["symbols"]) > 12 else "")] for e in r["module_code_edges"]]), ""]

    parts += ["## Граф файлов", "", "```mermaid", mermaid_files(r), "```", "",
              "Красный – fan-in ≥ 5, жёлтый – fan-out ≥ 6, фиолетовый – глобальное состояние.", ""]
    parts += ["## Граф пакетов", "", "```mermaid", mermaid_packages(r), "```", "",
              "Число на стрелке – сколько разных символов пакет-источник берёт из пакета-цели.", ""]
    parts += ["## Граф слоёв", "",
              "Слой модуля: `:feature:*` и `:core:designsystem` – ui, `:core:data` – data, "
              "`:core:domain` – domain, `:app` – app.", "",
              "```mermaid", mermaid_layers(r), "```", ""]
    parts += ["## Поток глобального состояния", "",
              "Сплошная стрелка – запись или вызов изменяющего метода, пунктир – чтение.", "",
              "```mermaid", mermaid_state(r), "```", ""]

    rows = sorted(r["files"], key=lambda f: (-f["transitive_dependents"], -f["fan_in"], -f["fan_out"]))
    parts += ["## Метрики файлов", "",
              "Fan-in – сколько файлов зависят от этого файла напрямую. "
              "Fan-out – от скольких файлов зависит он. "
              "Затронуто – сколько файлов зависят от него транзитивно.", "",
              md_table(["Файл", "Модуль", "Пакет", "Строк", "Fan-in", "Fan-out", "I", "Затронуто", "Доля"],
                       [[link(f["file"]), f["module"], f["package"], f["loc"], f["fan_in"], f["fan_out"],
                         f["instability"], f["transitive_dependents"], f"{int(f['impact_share'] * 100)}%"]
                        for f in rows]), ""]

    parts += ["## Метрики пакетов", "",
              "Ca – входящие пакеты, Ce – исходящие, I = Ce/(Ca+Ce), "
              "A – доля абстрактных типов, D = |A+I−1| – расстояние от главной последовательности.", "",
              md_table(["Пакет", "Модуль", "Слой", "Файлов", "Типов", "Ca", "Ce", "I", "A", "D", "Фреймворки"],
                       [[p["package"], p["module"], p["layer"], p["files"], p["types"], p["Ca"], p["Ce"], p["I"],
                         p["A"], p["D"],
                         "; ".join(f"{k} ({', '.join(v)})" for k, v in p["frameworks"].items()) or "–"]
                        for p in r["packages"]]), ""]

    parts += ["## Циклы", ""]
    for level, title in (("modules", "Модули"), ("files", "Файлы"), ("packages", "Пакеты"), ("layers", "Слои")):
        cyc = r["cycles"][level]
        parts.append(f"- {title}: " + ("нет" if not cyc else "; ".join(" ↔ ".join(c) for c in cyc)))
    parts += ["", "Правило R9 проверяет циклы модулей. Цикл пакетов внутри одного модуля "
              "не нарушает границ модулей и приведён для сведения.", ""]

    parts += ["## Символы с наибольшим влиянием", "",
              md_table(["Символ", "Вид", "Файл", "Прямых файлов", "Модулей", "Транзитивно", "Пользователи"],
                       [[f"`{s['symbol']}`", s["kind"], link(s["file"]), s["direct_users"], s["direct_modules"],
                         s["transitive_users"], ", ".join(s["users"])] for s in r["symbols"][:15]]), ""]

    mods = sorted({m for model in r["models"] for m in model["modules"]})
    parts += ["## Распространение моделей данных", "",
              "Ячейка – файлы модуля, которые используют модель.", "",
              md_table(["Модель", "Объявлена в"] + [f"`{m}`" for m in mods] + ["Модулей"],
                       [[f"`{m['model']}`", m["declared_in"]] +
                        [", ".join(m["modules"].get(x, [])) or "" for x in mods] + [len(m["modules"])]
                        for m in r["models"]]), ""]

    acc = r["global_state"]["access"]
    parts += ["## Обращения к глобальному состоянию", "",
              md_table(["Объект", "Файл", "Строка", "Доступ", "Член"],
                       [[a["object"], link(a["file"], a["line"]), a["line"], a["access"], f"`{a['member']}`"]
                        for a in acc]) if acc else "Нет.", ""]

    parts += ["## Зависимости UI от инфраструктуры", "",
              "UI-файлы (`:feature:*`, `:core:designsystem`), которые берут символы из `:app` или `:core:data`.", "",
              md_table(["UI-файл", "Цель", "Символы", "Строки"],
                       [[link(u["file"]), names.get(u["target"], u["target"]), ", ".join(u["symbols"]),
                         lines_str(u["lines"])] for u in r["ui_infra"]]) if r["ui_infra"] else "Нет.", ""]

    parts += ["## Кандидаты в неиспользуемый код", "",
              "Эвристика: имя больше нигде не встречается в main. Проверьте вручную.", "",
              md_table(["Символ", "Вид", "Где", "Используется в тестах"],
                       [[f"`{u['symbol']}`", u["kind"], link(u["file"], u["line"]),
                         "да" if u["used_in_tests"] else "нет"] for u in r["unused"]]), ""]

    parts += ["## Архитектурные правила", ""]
    rule_rows = [[rid, title, sum(v["rule"] == rid for v in r["violations"])] for rid, title in RULES]
    parts += [md_table(["Правило", "Описание", "Нарушений"], rule_rows), ""]
    if r["violations"]:
        parts += [md_table(["Правило", "Файл", "Строки", "Что"],
                           [[v["rule"], link(v["file"]) if v["file"] != "-" else "-", lines_str(v["lines"]),
                             v["detail"]] for v in r["violations"]]), ""]
    else:
        parts += ["Нарушений нет.", ""]

    parts += ["## Тесты → main", "",
              md_table(["Тест", "Зависит от", "Символы"],
                       [[Path(e["from"]).stem, names[e["to"]], ", ".join(e["symbols"])] for e in r["test_edges"]]), ""]
    return "\n".join(parts)


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--root", type=Path, default=Path.cwd(), help="корень проекта")
    parser.add_argument("--out", type=Path, default=None, help=f"каталог вывода (по умолчанию {OUT_DIR})")
    parser.add_argument("--strict", action="store_true", help="код возврата 1 при нарушениях правил")
    args = parser.parse_args(argv)

    root = args.root.resolve()
    out = (args.out or root / OUT_DIR).resolve()
    out.mkdir(parents=True, exist_ok=True)

    result = analyze(root)
    (out / "modules.mmd").write_text(mermaid_modules(result) + "\n", encoding="utf-8")
    (out / "files.mmd").write_text(mermaid_files(result) + "\n", encoding="utf-8")
    (out / "packages.mmd").write_text(mermaid_packages(result) + "\n", encoding="utf-8")
    (out / "layers.mmd").write_text(mermaid_layers(result) + "\n", encoding="utf-8")
    (out / "state.mmd").write_text(mermaid_state(result) + "\n", encoding="utf-8")
    (out / "metrics.md").write_text(render_markdown(result), encoding="utf-8")
    public = {k: v for k, v in result.items() if not k.startswith("_")}
    (out / "graph.json").write_text(json.dumps(public, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")

    v = result["violations"]
    print(f"Модулей: {len(result['modules'])}, файлов: {len(result['files'])}, рёбер: {len(result['file_edges'])}, "
          f"пакетов: {len(result['packages'])}, нарушений правил: {len(v)}")
    for item in v:
        print(f"  {item['rule']} {item['file']}: {item['detail']}")
    print(f"Отчёт: {out / 'metrics.md'}")
    return 1 if args.strict and v else 0


if __name__ == "__main__":
    sys.exit(main())
