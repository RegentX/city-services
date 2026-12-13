# Городские услуги – заметки для работы с кодом

## Команды

- Сборка и все модульные тесты: `./gradlew assembleDebug testDebugUnitTest :core:domain:test`. `:core:domain` – JVM-модуль, его тесты запускает отдельная задача.
- Тесты анализатора: `python3 -m unittest tools/arch/test_analyze.py`.
- Правила архитектуры: `python3 tools/arch/analyze.py --strict --out build/arch`. Без `--out` анализатор перезаписывает `docs/analysis/generated/`; коммитьте эти файлы, только если код действительно изменил отчёт.

## Границы модулей

- Модули экранов (`:feature:*`) зависят только от `:core:domain` и `:core:designsystem`, друг от друга – нет (R16).
- В `:core:data` всё `internal`, кроме `DataGraph`. Наружу выходят только доменные интерфейсы.
- `:core:domain` – чистый Kotlin, без Android.
- Маршруты `@Serializable` объявляет модуль своего экрана; граф навигации и переходы между модулями собирает `:app`.
- ViewModel экранов сеанса создают фабрики `UserGraph`; `UserGraph` – `ViewModelStoreOwner` экранов сеанса, `close()` удаляет их ViewModel.
- Тексты для пользователя (статусы, ошибки) – только в `:core:designsystem`.

## Документация

- Отклонения от ADR при реализации записывайте строкой в раздел 12 `docs/design/architecture.md`.
- `docs/analysis/report.md` – замороженный отчёт этапа 1. Не меняйте его.

## Зависимости

- Новая версия библиотеки должна быть выпущена не меньше 2 недель назад.
