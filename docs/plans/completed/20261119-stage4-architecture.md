# Этап 4: реализация архитектуры по ADR

## Overview
- Привести проект «Городские услуги» к архитектуре из [docs/design/architecture.md](../design/architecture.md) и ADR-001…008: 8 модулей, доменные модели, графы зависимостей `AppGraph`/`UserGraph`, хранилища на Room, транзакционная исходящая очередь заявок, синхронизация с уведомлениями, ViewModel с явными состояниями, навигация по состоянию сеанса.
- Решает проблемы этапа 1: архитектурные А1–А6 и дефекты П1–П12 (таблица 11.2 документа этапа 3).
- Объём – обязательная часть из [docs/adr/README.md](../adr/README.md#объём-реализации). Требования и критерии приёмки – в [спецификации](20261119-stage4-architecture-spec.md).
- Подход – постепенная замена (strangler fig): после каждой задачи приложение собирается, работает и проходит все тесты.

## Context (from discovery)
- Проект: Android, Kotlin 2.4.10, AGP 9.4.0 (встроенный Kotlin), Jetpack Compose (BOM 2026.08.00), Room 2.8.4 + KSP 2.3.11, DataStore 1.2.1, coroutines 1.11.0. Один модуль `:app`, пакет `ru.course.cityservices`.
- Исходные файлы: `app/src/main/kotlin/ru/course/cityservices/` – `core/ServiceLocator.kt`, `state/AppState.kt`, `model/Models.kt`, `network/{CityApi,FakeApi}.kt`, `storage/{AppDatabase,RequestDao,InstantConverter,SessionStore}.kt`, `domain/{DomainModels,RequestValidator}.kt`, `analytic/AnalyticsTracker.kt`, `ui/screen/*` (5 экранов), `ui/component/{ServiceCard,StatusBadge}.kt`, `ui/theme/Theme.kt`, `util/TimeFormat.kt`, `CityServicesApp.kt`, `MainActivity.kt`.
- Тесты: `app/src/test/kotlin/ru/course/cityservices/` – `RequestValidatorTest`, `TimeFormatTest` (проходят), `AnalyticsTrackerTest` и 2 теста `FakeApiTest` (падают намеренно, П11, П12).
- Анализатор архитектуры: `tools/arch/analyze.py` (один модуль, правила R1–R10, флаг `--strict`).
- Решения по ходу планирования: обязательная часть; `FakeApi` меняем; зависимости описываем вручную; тесты пишем после кода в той же задаче; постепенная замена.

## Development Approach
- **testing approach**: Regular (сначала код задачи, затем тесты в той же задаче)
- complete each task fully before moving to the next
- make small, focused changes
- **CRITICAL: every task MUST include new/updated tests** for code changes in that task
  - write unit tests for new functions/methods
  - write unit tests for modified functions/methods
  - add new test cases for new code paths
  - update existing test cases if behavior changes
  - tests cover both success and error scenarios
- **CRITICAL: all tests must pass before starting next task** - no exceptions
- **CRITICAL: update this plan file when scope changes during implementation**
- run tests after each change
- приложение должно собираться и запускаться после каждой задачи; временные «переходники» допустимы и удаляются в задаче, которая их заменяет
- пакеты при переносе файлов между модулями не переименовываются, если задача этого прямо не требует
- если реализация отходит от документа этапа 3, сначала обновить документ (раздел 12), затем код

## Testing Strategy
- **unit tests**: обязательны в каждой задаче. JVM-тесты на JUnit 4 и `kotlinx-coroutines-test`. Для слоя данных – фейковые реализации DAO и `CityApi` (DAO – интерфейсы, их легко подменить); Robolectric и инструментальные тесты не используются.
- **ViewModel**: тестируются чистые функции расчёта состояния и сами ViewModel с фейковыми хранилищами через `runTest` и `Dispatchers.setMain`.
- **e2e/UI-тестов в проекте нет**; ручная проверка на эмуляторе – в Post-Completion.
- команда тестов: `./gradlew assembleDebug testDebugUnitTest` (после задачи 2 – `./gradlew assembleDebug testDebugUnitTest :core:domain:test`).
- ⚠️ Gradle нужен доступ к Maven Central и Google Maven: команды сборки запускать вне песочницы.

## Progress Tracking
- mark completed items with `[x]` immediately when done
- add newly discovered tasks with ➕ prefix
- document issues/blockers with ⚠️ prefix
- update plan if implementation deviates from original scope
- keep plan in sync with actual work done

## Solution Overview
- **Порядок (ADR-008, раздел «План миграции»)**: зелёная база → модули и перенос кода без изменений → доменный слой → сеть → Room и хранилища → очередь доставки → синхронизация → графы и сеанс (с временным фасадом вместо `ServiceLocator`) → ViewModel пяти экранов → навигация по сеансу и удаление `ServiceLocator`/`AppState` → закрытие границ и анализатор → приёмка.
- **Временный фасад**: в задаче 9 `ServiceLocator` превращается в тонкий переходник к `AppGraph`/`UserGraph`, чтобы старые экраны работали, пока их не переведут на ViewModel. В задаче 14 фасад удаляется.
- **Модули зависят по схеме этапа 3**, но до задачи 15 модули экранов временно могут видеть `:core:data` через `:app`; в задаче 15 зависимости сужаются, а внутренности `:core:data` становятся `internal`.

## Technical Details
- Интерфейсы, модели, таблицы, состояния и сценарии – разделы 6–9 [документа этапа 3](../design/architecture.md). План на них ссылается и не повторяет их.
- База данных: версия 2, таблицы `requests` (ключ – строка UUID или `server-<номер>`) и `notifications` (уникальный индекс `requestId + toStatus`), пересоздание без миграции.
- Сеанс: DataStore (`userId`, `username`, `displayName`).
- WorkManager: уникальная задача `outbox`, политика `KEEP`, условие «есть сеть», экспоненциальная пауза; собственная `WorkerFactory` через `Configuration.Provider`; стандартный инициализатор WorkManager отключается в манифесте.
- Опрос: интервал 30 с, удвоение паузы при ошибке до 5 мин; работает только при видимом приложении (`ProcessLifecycleOwner`) и наличии заявок в статусах `CREATED`/`ACCEPTED`/`IN_PROGRESS`.
- `FakeApi`: изменения из таблицы 6.3 документа этапа 3; второй пользователь `user2 / user2` с `id = 2`.

## What Goes Where
- **Implementation Steps** (`[ ]` checkboxes): изменения кода, тестов, сборки и документации в этом репозитории.
- **Post-Completion** (без чекбоксов): ручная проверка на эмуляторе, запуск CI на GitHub, вопросы преподавателю.

## Implementation Steps

### Task 1: Зелёная база – исправить П11 и П12

**Files:**
- Modify: `app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt`
- Modify: `app/src/main/kotlin/ru/course/cityservices/analytic/AnalyticsTracker.kt`
- Modify: `app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt`
- Modify: `app/src/test/kotlin/ru/course/cityservices/network/FakeApiTest.kt`
- Modify: `app/src/test/kotlin/ru/course/cityservices/analytic/AnalyticsTrackerTest.kt`

- [x] в `FakeApi` заменить общий счётчик `calls` отдельными счётчиками для `login`, `getServices`, `getRequests`, `createRequest`; правила сбоев (5-й, 7-й, 11-й, 13-й вызов) не менять
- [x] выделить интерфейс `Analytics { fun track(event: String, params: Map<String, String>) }` и реализацию `LogcatAnalytics` (временная строковая форма; типизированные события – задача 4); `ServiceLocator` использует интерфейс
- [x] переписать `FakeApiTest`: каждый тест создаёт свой `FakeApi`, проверяет сбой на 5-м `createRequest` и что сбой одного метода не сдвигает счётчик другого
- [x] заменить `AnalyticsTrackerTest` тестом с `FakeAnalytics` (записывает события в список) на JVM
- [x] run tests – все 16+ тестов проходят (до этого 3 падали)

### Task 2: Каталог версий и 8 пустых модулей

**Files:**
- Create: `gradle/libs.versions.toml`
- Modify: `settings.gradle.kts`, `build.gradle.kts`, `app/build.gradle.kts`
- Create: `core/domain/build.gradle.kts`, `core/data/build.gradle.kts`, `core/designsystem/build.gradle.kts`
- Create: `feature/auth/build.gradle.kts`, `feature/catalog/build.gradle.kts`, `feature/requests/build.gradle.kts`, `feature/notifications/build.gradle.kts`
- Create: `core/domain/src/test/kotlin/ru/course/cityservices/domain/ModuleSmokeTest.kt`

- [x] перенести версии зависимостей и плагинов в `gradle/libs.versions.toml`; добавить плагин `org.jetbrains.kotlin.jvm` той же версии Kotlin
- [x] создать модули: `:core:domain` (Kotlin JVM, JUnit, coroutines-core), `:core:data` (Android library, Room+KSP, DataStore), `:core:designsystem` и 4 `:feature:*` (Android library, Compose); namespace вида `ru.course.cityservices.<модуль>`
- [x] подключить модули в `settings.gradle.kts`; `:app` зависит от всех
- [x] написать минимальный тест в `:core:domain`, подтверждающий, что JVM-модуль собирается и тестируется
- [x] run tests – `./gradlew assembleDebug testDebugUnitTest :core:domain:test` проходит

### Task 3: Перенести существующий код по модулям без изменений

**Files:**
- Move: `domain/*` → `core/domain/src/main/kotlin/...`, тест `RequestValidatorTest` → `core/domain/src/test/...`
- Move: `ui/theme/Theme.kt`, `ui/component/StatusBadge.kt`, `util/TimeFormat.kt` → `core/designsystem/...`, тест `TimeFormatTest` → `core/designsystem/src/test/...`
- Move: `network/*`, `storage/*`, `model/Models.kt`, `analytic/*` → `core/data/...`, тесты `FakeApiTest`, тест аналитики → `core/data/src/test/...`
- Modify: `app/build.gradle.kts`, `core/*/build.gradle.kts`

- [x] перенести файлы с сохранением пакетов (импорты в `:app` не меняются); `ServiceCard` пока остаётся в `:app`, потому что зависит от `ServiceResponse`
- [x] объявить зависимости: `:core:designsystem` → `:core:domain`; `:core:data` → `:core:domain`; `:app` → все
- [x] перенести тесты в модули вместе с кодом
- [x] проверить, что приложение собирается и запускается как раньше (assembleDebug проходит; запуск на эмуляторе пропущен – не автоматизируется)
- [x] run tests – тесты всех модулей проходят

### Task 4: Доменный слой – модели, ошибки, интерфейсы, сценарии использования

**Files:**
- Create: `core/domain/src/main/kotlin/ru/course/cityservices/domain/model/*.kt` (идентификаторы, `Session`, `CityService`, `ServiceRequest`, `RequestDraft`, `Notification`, `DeliveryState`, `CatalogState`)
- Create: `core/domain/src/main/kotlin/ru/course/cityservices/domain/{Outcome,Errors,AnalyticsEvent,Repositories,RequestSync}.kt`
- Create: `core/domain/src/main/kotlin/ru/course/cityservices/domain/usecase/{LoginUseCase,SubmitRequestUseCase}.kt`
- Modify: `core/domain/src/main/kotlin/ru/course/cityservices/domain/{DomainModels,RequestValidator}.kt`
- Modify: `core/data/.../analytic/*` (типизированные события), `app/.../core/ServiceLocator.kt` (временный перевод ошибок валидации в текст)
- Create: `core/designsystem/src/main/kotlin/ru/course/cityservices/ui/text/ErrorTexts.kt`
- Create: тесты в `core/domain/src/test/...`

- [x] добавить доменные модели и типы идентификаторов по разделу 7.1 документа этапа 3 (все неизменяемые, без `var`)
- [x] добавить `Outcome`, `DataError`, `LoginError`, `ValidationError`, `SyncStatus`, `AnalyticsEvent` и интерфейсы `SessionRepository`, `CatalogRepository`, `RequestRepository`, `NotificationRepository`, `RequestSync`, `Analytics` (раздел 6.1); `Analytics` переходит на `AnalyticsEvent`, `LogcatAnalytics` обновляется
- [x] `RequestValidator` возвращает `List<ValidationError>` и проверяет адрес (П4); тексты ошибок – в `ErrorTexts` модуля `:core:designsystem`
- [x] `StatusRules.classify(from, to)` → «вперёд на шаг / через шаг / назад»
- [x] `LoginUseCase` (пустые поля → `LoginError.EmptyFields`) и `SubmitRequestUseCase` (проверка → `enqueue` → событие `RequestQueued`)
- [x] `ServiceLocator` временно переводит `ValidationError` в текст через `ErrorTexts`, поведение экрана заявки не меняется
- [x] write tests: `RequestValidator` (все 3 ошибки и успех), `StatusRules.classify` (все переходы), `LoginUseCase` и `SubmitRequestUseCase` с фейковыми хранилищами (успех и ошибки)
- [x] run tests – must pass before next task

### Task 5: Сеть – DTO, новый контракт `CityApi`, изменения `FakeApi`

**Files:**
- Create: `core/data/src/main/kotlin/ru/course/cityservices/network/dto/*.kt` (`AuthDto`, `ServiceDto`, `RequestDto`, `CreateRequestDto`, `ApiError`)
- Modify: `core/data/.../network/{CityApi,FakeApi}.kt`
- Create: `core/data/src/main/kotlin/ru/course/cityservices/network/NetworkMappers.kt`
- Modify: `app/.../core/ServiceLocator.kt` (временное преобразование DTO в старые модели)
- Modify/Create: тесты в `core/data/src/test/...`

- [x] ввести DTO по разделу 7.2; `CityApi` – сигнатуры раздела 6.2
- [x] `FakeApi`: словарь `clientRequestId → заявка` (повтор возвращает существующую), отказ `ApiError.Rejected` для адреса без цифры, `AuthDto.errorCode` (`INVALID_CREDENTIALS`, `UNAVAILABLE`), второй пользователь `user2 / user2` (`id = 2`)
- [x] преобразователи DTO → домен: `ServiceDto → CityService`, `AuthDto → Session/LoginError`, разбор статуса с `ContractViolation` для неизвестного значения (П10)
- [x] `ServiceLocator` временно отправляет `clientRequestId` и переводит DTO в старые модели, приложение работает как раньше
- [x] write tests: `FakeApi` (повтор с тем же ключом не создаёт заявку, потерянный ответ + повтор, отказ адреса, коды ошибок входа, второй пользователь видит только свою демо-заявку)
- [x] write tests: преобразователи (успех, неизвестный статус, ошибки входа)
- [x] run tests – must pass before next task

### Task 6: Room v2 и хранилища данных

**Files:**
- Create: `core/data/src/main/kotlin/ru/course/cityservices/storage/{RequestEntity,NotificationEntity,NotificationDao,StorageMappers}.kt`
- Modify: `core/data/.../storage/{AppDatabase,RequestDao,SessionStore}.kt`
- Create: `core/data/src/main/kotlin/ru/course/cityservices/data/{SessionRepositoryImpl,CatalogRepositoryImpl,RoomRequestRepository,RoomNotificationRepository,DataGraph}.kt`
- Create: тесты и фейки в `core/data/src/test/...`

- [x] сущности и DAO по разделам 6.2 и 7.3 (база версии 2, пересоздание без миграции, уникальный индекс уведомлений); старую сущность `RequestResponse` пока не удалять – она нужна старым экранам до задачи 9
- [x] преобразователи сущность ↔ домен
- [x] `SessionRepositoryImpl` (вход через `CityApi`, сеанс в DataStore, выход), `CatalogRepositoryImpl` (состояние в памяти), `RoomRequestRepository(userId)` (`observeMine`, `enqueue` – запись `PENDING` и вызов планировщика через интерфейс `OutboxScheduler`), `RoomNotificationRepository(userId)`
- [x] `DataGraph` – публичный вход в модуль (раздел 6.2); планировщик очереди пока заглушка, реализация – задача 7
- [x] write tests: преобразователи сущностей; хранилища с фейковыми DAO и `CityApi` – отбор по пользователю (П3), `enqueue` создаёт одну строку с UUID и `PENDING`, вход/выход/ошибки входа, загрузка каталога и ошибка сети
- [x] run tests – must pass before next task
- ⚠️ старая таблица переименована в `legacy_requests` (DAO `LegacyRequestDao`), чтобы имя `requests` занял `RequestEntity`; интерфейс `OutboxScheduler` и заглушка `NoOpOutboxScheduler` созданы уже здесь в `data/outbox/OutboxScheduler.kt`; `SessionStore` реализует интерфейс `SessionStorage` для JVM-тестов

### Task 7: Транзакционная исходящая очередь заявок

**Files:**
- Create: `core/data/src/main/kotlin/ru/course/cityservices/data/outbox/{OutboxScheduler,OutboxSender,OutboxWorker,OutboxReconciler,CityWorkerFactory}.kt`
- Modify: `core/data/.../data/DataGraph.kt`, `gradle/libs.versions.toml`, `core/data/build.gradle.kts` (WorkManager)
- Create: тесты в `core/data/src/test/.../outbox/`

- [x] `OutboxScheduler` – уникальная задача WorkManager (`KEEP`, есть сеть, экспоненциальная пауза)
- [x] `OutboxSender` – отправляет `PENDING`-заявки текущего пользователя по одной, пока очередь не опустеет; успех → `serverId` + `DELIVERED`; `ApiError.Rejected` → `REJECTED` + причина; сетевая ошибка → повтор; без сеанса ничего не делает; единственный, кто пишет `serverId`/`delivery`/`rejectReason`
- [x] `OutboxWorker` вызывает `OutboxSender`; `OutboxReconciler` ставит задачу, если есть `PENDING`; `CityWorkerFactory` для `Configuration.Provider`
- [x] write tests для `OutboxSender`: успех; потерянный ответ и повтор – одна заявка на сервере и одна строка в базе (П1); отказ адреса; сетевая ошибка → заявка остаётся `PENDING` и результат «повторить»; нет сеанса; чужие заявки не отправляются
- [x] write tests для `OutboxReconciler`: ставит задачу только при наличии `PENDING`
- [x] run tests – must pass before next task
- ⚠️ WorkManager 2.12.0; заглушка `NoOpOutboxScheduler` удалена, `DataGraph` использует `WorkManagerOutboxScheduler`. Отключение стандартного инициализатора в манифесте и `Configuration.Provider` – в задаче 9 вместе с `CityServicesApplication` (до неё `DataGraph` в приложении не используется). `OutboxSender.sendAll()` возвращает `OutboxResult.DONE`/`RETRY` и останавливает проход на первой сетевой ошибке; параметры задачи вынесены в `outboxWorkRequest()` и проверены JVM-тестом

### Task 8: Синхронизация статусов и уведомления

**Files:**
- Create: `core/data/src/main/kotlin/ru/course/cityservices/data/sync/{RequestUpdatesSource,PollingUpdatesSource,PollingPolicy,RequestSyncImpl}.kt`
- Modify: `core/data/.../storage/{RequestDao,NotificationDao}.kt` (транзакционный метод применения перехода), `core/data/.../data/DataGraph.kt`
- Create: тесты в `core/data/src/test/.../sync/`

- [x] `RequestSyncImpl.apply(dtos)`: ключ `clientRequestId` или `server-<номер>`; новые серверные заявки вставляются без уведомления; переход вперёд – статус + одно уведомление в одной транзакции; назад – статус без уведомления + `ContractViolation`; неизвестный статус – без изменений + `ContractViolation`; локальные заявки, которых нет в ответе, не удаляются; защита `Mutex`
- [x] `PollingPolicy`: интервал 30 с, удвоение до 5 мин при ошибке, опрос только при видимом приложении и активных заявках; `refreshNow()` – немедленный опрос; `status: StateFlow<SyncStatus>`
- [x] write tests: сопоставление (2 опроса демо-заявок → 4 строки, не 8; своя заявка находится по `clientRequestId`), 4 вида переходов, повторное применение того же перехода не создаёт второе уведомление
- [x] write tests для политики с виртуальным временем: нет запросов, если все заявки выполнены или приложение скрыто; пауза удваивается после ошибки; `refreshNow()` опрашивает сразу
- [x] run tests – must pass before next task
- ⚠️ транзакция – интерфейс `TransactionRunner` (`storage/TransactionRunner.kt`, Room `withTransaction`) вместо метода DAO: одна транзакция охватывает `requests` и `notifications`; в `RequestDao` добавлен `listForUser`. `RequestUpdatesSource` дополнен `status` и `refreshNow()`; `refreshNow()` опрашивает без проверки условий политики. Видимость приложения – `ProcessLifecycleOwner` в `DataGraph.requestSync(userId, scope)` (зависимость `lifecycle-process`); в задаче 9 при отключении инициализатора WorkManager в манифесте удалять только его `meta-data`, а не весь `InitializationProvider`. Отклонения записаны в раздел 12 документа этапа 3

### Task 9: Графы зависимостей, сеанс и временный фасад

**Files:**
- Create: `app/src/main/kotlin/ru/course/cityservices/di/{AppGraph,UserGraph,SessionManager,SessionState}.kt`
- Create: `app/src/main/kotlin/ru/course/cityservices/CityServicesApplication.kt`
- Modify: `app/src/main/AndroidManifest.xml` (класс `Application`, отключение стандартного инициализатора WorkManager)
- Modify: `app/.../core/ServiceLocator.kt` (фасад над графами), `app/.../ui/screen/RequestsScreen.kt` и `core/designsystem/.../StatusBadge.kt` (доменные `ServiceRequest` и `RequestStatus`)
- Delete: `core/data/.../model/Models.kt` (`RequestResponse`, `NotificationItem`), старая сущность
- Create: тесты в `app/src/test/.../di/`

- [x] `AppGraph` (объекты процесса из `DataGraph`), `SessionManager` (следит за `SessionRepository.session`, создаёт/закрывает `UserGraph`, `state: StateFlow<SessionState>`), `UserGraph` (хранилища с `UserId`, синхронизация, `OutboxReconciler` при создании, `ViewModelStore`, `close()`)
- [x] `CityServicesApplication` создаёт `AppGraph` и отдаёт `WorkerFactory`
- [x] `ServiceLocator` становится тонким переходником к `AppGraph`/`UserGraph`; `AppState` читает данные через него; старые экраны работают; опрос в `CityServicesApp` вызывает `RequestSync.refreshNow()`
- [x] экран заявок и `StatusBadge` переходят на доменные модели; удалить `RequestResponse`, `NotificationItem` и старую таблицу
- [x] write tests для `SessionManager`: восстановление сеанса → `LoggedIn`; вход → новый `UserGraph`; выход → `close()` вызван и состояние `LoggedOut` только после очистки DataStore; смена пользователя закрывает старый граф
- [x] write tests для `UserGraph.close()`: ViewModel из его `viewModelStore` получает `onCleared()`, корутины сеанса отменены
- [x] run tests – must pass before next task
- ⚠️ `UserGraph` получает зависимости явно (фабрика `RequestSync` от scope сеанса, `reconcileOutbox`), собирает его `AppGraph`; `viewModelFactory` появится с ViewModel экранов (задачи 10–14). Старые экраны каталога и карточки уже принимают доменный `CityService`, поэтому `model/Models.kt` удалён целиком (с `ServiceResponse`). Версия базы осталась 2 по спецификации: после сборок задач 6–8 приложение на устройстве нужно переустановить. Уточнения записаны в раздел 12 документа этапа 3

### Task 10: Экран входа на ViewModel

**Files:**
- Create: `feature/auth/src/main/kotlin/ru/course/cityservices/feature/auth/{LoginUiState,LoginViewModel,LoginRoute,LoginScreen}.kt`
- Modify: `app/.../CityServicesApp.kt`, `app/.../di/AppGraph.kt` (фабрика `LoginViewModel`)
- Delete: `app/.../ui/screen/LoginScreen.kt`
- Create: тесты в `feature/auth/src/test/...`

- [x] `LoginUiState` (`Editing`, `Submitting`), чистая функция/редуктор состояния, `LoginViewModel(LoginUseCase)`; тексты ошибок из `:core:designsystem`; кнопка демо-доступа сохраняется
- [x] `LoginRoute`/`LoginScreen`; успешный вход больше не вызывает навигацию напрямую – экран меняет `SessionState` (до задачи 14 корень реагирует на смену состояния)
- [x] write tests: состояние при пустых полях, неверном пароле, недоступном сервере, успешном входе; кнопка заблокирована во время `Submitting`
- [x] run tests – must pass before next task
- ⚠️ `Submitting` хранит логин и пароль, чтобы вернуть их в форму после ошибки. Пустые поля проверяет только `LoginUseCase` (одна проверка). После успеха состояние `Editing(username)` без пароля: ViewModel входа живёт в хранилище Activity и снова показывается после выхода. Корень выбирает экраны по `SessionState` (`Restoring` → заставка, `LoggedOut` → вход, `LoggedIn` → `key(userId)` + строковая навигация сеанса); `ServiceLocator.login/restoreSession` удалены

### Task 11: Каталог и карточка услуги на ViewModel

**Files:**
- Create: `feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/{CatalogUiState,CatalogViewModel,CatalogRoute,CatalogScreen,ServiceDetailUiState,ServiceDetailViewModel,ServiceDetailRoute,ServiceDetailScreen,ServiceCard}.kt`
- Modify: `app/.../CityServicesApp.kt`, `app/.../di/UserGraph.kt`
- Delete: `app/.../ui/screen/{ServicesScreen,ServiceDetailScreen}.kt`, `app/.../ui/component/ServiceCard.kt`
- Create: тесты в `feature/catalog/src/test/...`

- [x] `CatalogViewModel(CatalogRepository, NotificationRepository, SessionRepository, Analytics)`: имя, услуги, счётчик непрочитанных, ошибка каталога своя (не общий `lastError`), событие `ServiceOpened` из ViewModel, выход через `SessionRepository.logout()`
- [x] `ServiceDetailViewModel(serviceId, CatalogRepository, SubmitRequestUseCase)`: форма, ошибки у полей, результат `Queued` → переход к истории; пока навигация на строках – `serviceId` передаётся параметром вместо `AppState.selectedService`
- [x] ключи у элементов `LazyColumn` (П8), `ServiceCard` переезжает в модуль каталога и принимает `CityService`
- [x] write tests: функции состояния каталога (загрузка, данные, ошибка, счётчик), карточки (форма, ошибки валидации, `Queued`, услуга не найдена), событие аналитики при открытии услуги
- [x] run tests – must pass before next task
- ⚠️ ViewModel каталога и карточки уже живут в `ViewModelStore` `UserGraph` (`LocalViewModelStoreOwner` в `SessionScreens`), чтобы выход удалял их и новый пользователь не видел чужого каталога; `NavHost` по-прежнему в задаче 14. Строки навигации заменены временным `sealed interface SessionScreen` с `ServiceDetail(serviceId)`. `ViewModel` карточки хранится с ключом `service-detail-<id>`, после `Queued` форма снова пустая (`onQueuedHandled`). `AppState` больше не нужен и удалён; в `ServiceLocator` остались только заявки, уведомления и `refreshRequests`. В `UserGraph` добавлены `CatalogRepository` и `SessionRepository` для фабрик

### Task 12: История заявок на ViewModel

**Files:**
- Create: `feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/{RequestsUiState,StatusFilter,RequestsViewModel,RequestsRoute,RequestsScreen}.kt`
- Modify: `core/designsystem/.../StatusBadge.kt` (пометки доставки «Ожидает отправки», «Отклонена»)
- Delete: `app/.../ui/screen/RequestsScreen.kt`
- Create: тесты в `feature/requests/src/test/...`

- [x] `requestsUiState(requests, filter, sync)` – чистая функция; фильтрация и сортировка в ней (П9); `RequestsViewModel(RequestRepository, RequestSync)` вызывает `refreshNow()` при открытии
- [x] `RequestsScreen` с ключами `RequestId`, пометками доставки и причиной отказа
- [x] write tests: `Loading`, `Empty` с ошибкой синхронизации, `Content` с фильтром, сортировка по дате, отображение `PENDING`/`REJECTED`, `refreshNow()` при старте ViewModel
- [x] run tests – must pass before next task
- ⚠️ `StatusFilter` – `enum` (`All` + по значению на каждый `RequestStatus`), строка списка – `RequestItem` (причина отказа только у `REJECTED`). `refreshNow()` вызывается в `init` ViewModel и кнопкой «Обновить» (`onRefresh`): пока ViewModel живёт в `ViewModelStore` `UserGraph`, повторное открытие экрана её не пересоздаёт; с `NavHost` (задача 14) ViewModel создаётся на каждое открытие. `DeliveryBadge` добавлен в `StatusBadge.kt`. Из `ServiceLocator` удалён `observeRequests`; `refreshRequests` остаётся для опроса в корне до задачи 14

### Task 13: Уведомления на ViewModel

**Files:**
- Create: `feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/{NotificationsUiState,NotificationsViewModel,NotificationsRoute,NotificationsScreen}.kt`
- Delete: `app/.../ui/screen/NotificationsScreen.kt`
- Create: тесты в `feature/notifications/src/test/...`

- [x] `NotificationsViewModel(NotificationRepository)`: список, отметка о прочтении через `markRead` (П7); текст уведомления собирается в интерфейсе из `from`/`to`
- [x] ключи `NotificationId` у элементов списка
- [x] write tests: `Empty`, `Content`, `markRead` вызывает хранилище и состояние обновляется из потока
- [x] run tests – must pass before next task
- ⚠️ Строка списка – `NotificationItem` (статусы `from`/`to`, без готового текста); текст собирает `NotificationItem.text()` в модуле экрана из `RequestStatus.title` – те же названия, что у `StatusBadge`. Порядок (новые сверху) задаёт хранилище (`ORDER BY createdAt DESC`), чистая функция его не меняет. В `UserGraph` добавлена `notificationsViewModelFactory`. Из `ServiceLocator` удалены `observeNotifications` и `markRead`; остаётся `refreshRequests` для опроса в корне до задачи 14

### Task 14: Навигация по сеансу, удаление `ServiceLocator` и `AppState`

**Files:**
- Create: `app/src/main/kotlin/ru/course/cityservices/navigation/{CityServicesRoot,SessionNavHost,Routes}.kt`
- Create: `feature/*/src/main/kotlin/.../{Auth,Catalog,Requests,Notifications}Navigation.kt` (функции `NavGraphBuilder` с переходами через лямбды)
- Modify: `app/.../MainActivity.kt` (корень, очистка `viewModelStore` графа при `isFinishing`), `gradle/libs.versions.toml` (Navigation Compose, kotlinx.serialization, lifecycle-runtime-compose, lifecycle-process)
- Delete: `app/.../CityServicesApp.kt`, `app/.../core/ServiceLocator.kt`, `app/.../state/AppState.kt`
- Create: тесты в `app/src/test/.../navigation/`

- [x] `CityServicesRoot`: `Restoring` → заставка, `LoggedOut` → вход, `LoggedIn` → `key(userId)` + `LocalViewModelStoreOwner` = `UserGraph` + `SessionNavHost` (раздел 6.4 и 10 документа этапа 3)
- [x] маршруты `Catalog`, `ServiceDetail(serviceId)`, `Requests`, `Notifications` – `@Serializable`; модули экранов не знают маршрутов друг друга
- [x] удалить `ServiceLocator`, `AppState`, строковую навигацию и опрос в `LaunchedEffect` (П5, П6)
- [x] write tests: преобразование `SessionState` в набор экранов (чистая функция), маршрут `ServiceDetail` сохраняет `serviceId` при сериализации, фабрики ViewModel в `UserGraph` создают ViewModel с зависимостями сеанса
- [x] run tests – must pass before next task
- ⚠️ Маршруты объявлены в модулях своих экранов (`CatalogNavigation.kt`, `RequestsNavigation.kt`, `NotificationsNavigation.kt`), а не в `app/.../navigation/Routes.kt`: `composable<T>` в функции модуля требует класс маршрута. Чистая функция корня – `rootContentOf(SessionState): RootContent` в `navigation/RootContent.kt`. `AuthNavigation.kt` не создан: вход – один экран вне `NavHost`, корень показывает `LoginRoute`. `serviceId` читается через `NavBackStackEntry.toRoute()` и передаётся фабрике `UserGraph`; конструктор `ServiceDetailViewModel` не менялся (раздел 12 документа этапа 3). Тест сериализации `ServiceDetail` – в `feature/catalog/src/test`, рядом с маршрутом. `AppState` удалён ещё в задаче 11. Зависимости: Navigation Compose 2.10.2, kotlinx.serialization 1.12.0 (1.13.0 вышла 11.11.2026, моложе 2 недель), плагин `kotlin.plugin.serialization` версии Kotlin, `lifecycle-runtime-compose` (корень на `collectAsStateWithLifecycle`); `lifecycle-process` уже был в каталоге

### Task 15: Закрыть границы модулей, анализатор и CI

**Files:**
- Modify: `core/data/src/main/kotlin/**` (`internal` для DTO, сущностей, DAO, `FakeApi`, преобразователей, реализаций)
- Modify: `feature/*/build.gradle.kts`, `app/build.gradle.kts` (зависимости строго по разделу 3 документа этапа 3)
- Modify: `tools/arch/analyze.py` (несколько модулей: исходники `*/src/main/kotlin`, граф модулей из `build.gradle.kts`, правила R1–R10 по модулям, запрет зависимостей между `:feature:*`)
- Create: `tools/arch/test_analyze.py`
- Create: `.github/workflows/ci.yml`
- Modify: `docs/analysis/generated/*` (перегенерировать; добавлен `modules.mmd`)
- Modify: `docs/design/architecture.md` (раздел 6.2 – `DataGraph.reconcileOutbox`, раздел 12 – R9 и `internal`)

- [x] объявить внутренности `:core:data` `internal`; модули экранов зависят только от `:core:domain` и `:core:designsystem`
- [x] обновить `analyze.py` для многомодульного проекта; R1–R10 переформулировать для модулей (UI = `:feature:*`, данные = `:core:data`); добавить проверку зависимостей между модулями экранов
- [x] `python3 tools/arch/analyze.py --strict` завершается с кодом 0
- [x] CI: сборка, `testDebugUnitTest`, `:core:domain:test`, `analyze.py --strict`
- [x] write tests (`unittest`) для анализатора: разбор `build.gradle.kts`, обнаружение запрещённой зависимости `:feature:a → :feature:b`, обнаружение импорта `:core:data` из модуля экрана
- [x] run tests – Gradle-тесты и `python3 -m unittest tools/arch/test_analyze.py` проходят
- ⚠️ R9 проверяет циклы модулей; циклы пакетов внутри модуля (`domain` ↔ `domain.model`, `data` ↔ `data.sync`) показаны в отчёте для сведения (раздел 12 документа этапа 3). Проверка `:feature:a → :feature:b` названа R16 по ADR-008
- команда тестов анализатора: `python3 -m unittest tools/arch/test_analyze.py` (из корня проекта, без `__init__.py`)

### Task 16: Verify acceptance criteria
- [x] пройти критерии раздела 5 спецификации: сборка, 0 упавших тестов, `analyze.py --strict` = 0
- [x] сверить список обязательных тестов из спецификации (п. 5.3) с написанными
- [x] сверить код с документом этапа 3; отклонения записать в его раздел 12
- [x] заполнить фактические значения в таблице 11.3 документа этапа 3 (нарушения правил, падающие тесты)
- [x] run full test suite: `./gradlew assembleDebug testDebugUnitTest :core:domain:test` и `python3 -m unittest tools/arch/test_analyze.py`

**Результаты проверки (19.11.2026)**

Критерии раздела 5 спецификации:
1. Сборка и тесты – успешно, 0 упавших из 179: `:app` 19, `:core:data` 83, `:core:designsystem` 7, `:core:domain` 23, `:feature:auth` 8, `:feature:catalog` 21, `:feature:notifications` 7, `:feature:requests` 11 (файлы `*/build/test-results/`). Тесты анализатора: 20, 0 упавших.
2. `analyze.py --strict` – код возврата 0, нарушений R1–R10 – 0; файлы `docs/analysis/generated/*` не изменились.
3. Обязательные тесты есть: преобразователи – `NetworkMappersTest`, `StorageMappersTest`; `RequestValidatorTest`; `StatusRulesTest`; `LoginUseCaseTest`, `SubmitRequestUseCaseTest`; `OutboxSenderTest` (успех, потерянный ответ, отказ, нет сеанса); `RequestSyncImplTest` (сопоставление, вперёд, через шаг, назад, неизвестный статус, гонка уведомлений); правила опроса – `PollingPolicyTest`, `PollingUpdatesSourceTest`; `SessionManagerTest`; функции расчёта состояния пяти экранов – `LoginViewModelTest` (`reduceLogin`), `CatalogViewModelTest`, `ServiceDetailViewModelTest` (`reduceServiceDetail`), `RequestsViewModelTest`, `NotificationsViewModelTest`.
4. Ф1–Ф17 на эмуляторе – manual, see Post-Completion (skipped - not automatable). Модульные тесты покрывают логику: Ф1 – `LoginUseCaseTest`, `LoginViewModelTest`, `SessionRepositoryImplTest`; Ф2 – `SessionManagerTest`, `SessionRepositoryImplTest`; Ф3 – `SessionManagerTest` (выход после очистки DataStore), `RootContentTest`; Ф4 – `CatalogViewModelTest`, `FakeApiTest` (8 услуг); Ф5 – `CatalogRoutesTest` (поворот – только вручную); Ф6 – `RequestValidatorTest`, `ServiceDetailViewModelTest`; Ф7 – `RoomRequestRepositoryTest`, `ServiceDetailViewModelTest`; Ф8 – `OutboxSenderTest`, `FakeApiTest`, `RequestSyncImplTest`; Ф9 – `OutboxWorkRequestTest`, `OutboxReconcilerTest`; Ф10 – `OutboxSenderTest`, `FakeApiTest`; Ф11 – `RequestsViewModelTest`, `RoomRequestRepositoryTest`; Ф12 – `PollingUpdatesSourceTest`, `RequestsViewModelTest`; Ф13 – `RequestSyncImplTest`; Ф14 – `RequestSyncImplTest`; Ф15 – `RoomNotificationRepositoryTest`; Ф16 – `NotificationsViewModelTest`, `CatalogViewModelTest`; Ф17 – `UserGraphTest`, `SessionManagerTest`, `RootContentTest`, `FakeApiTest`.
5. Документ этапа 3 сверен с кодом (разделы 3–10); 5 новых уточнений записаны в раздел 12, столбец «Фактически» таблицы 11.3 заполнен.

Архитектурные требования А1–А12 – все выполнены:
- А1 pass – 8 модулей в `settings.gradle.kts`.
- А2 pass – `:core:domain` на плагине `kotlin.jvm`, зависит только от `kotlinx-coroutines-core`.
- А3 pass – `:feature:*` подключают только `:core:domain` и `:core:designsystem`; R16 в `analyze.py` = 0.
- А4 pass – в `:core:data` публичен только `DataGraph`; реализации хранилищ тоже `internal` (раздел 12).
- А5 pass – `ServiceLocator` и `AppState` в коде не встречаются; R10 = 0.
- А6 pass – `RoomRequestRepository` и `RoomNotificationRepository` получают `UserId`; все чтения DAO отбираются по `userId`.
- А7 pass – у каждого метода записи DAO указан единственный хозяин (`RequestDao`, `NotificationDao`).
- А8 pass – у пяти экранов `sealed interface XxxUiState` и чистая функция расчёта (`reduceLogin`, `catalogUiState`, `reduceServiceDetail`, `requestsUiState`, `notificationsUiState`).
- А9 pass – корень выбирает экраны через `rootContentOf(SessionState)`; маршрут `ServiceDetail(serviceId: Long)`; `UserGraph` – `ViewModelStoreOwner`, проверено `UserGraphTest`.
- А10 pass – слой данных возвращает типы `DataError`/`LoginError`; тексты – `ErrorTexts` в `:core:designsystem`. Причина отказа приходит от сервера как данные (раздел 12).
- А11 pass – `analyze.py --strict` = 0.
- А12 pass – `.github/workflows/ci.yml`: сборка, `testDebugUnitTest`, `:core:domain:test`, тесты анализатора и `analyze.py --strict`. Запуск на GitHub – в Post-Completion.

- ⚠️ `SessionManager.logout()` в приложении не вызывается: выход идёт через `SessionRepository.logout()` из `CatalogViewModel`, `SessionManager` реагирует на `session = null`. Метод оставлен (покрыт `SessionManagerTest`), уточнение – в разделе 12 документа этапа 3. После ревью метод удалён, `SessionManagerTest` проверяет путь через `CatalogViewModel`

### Task 17: [Final] Update documentation
- [x] обновить `README.md`: модули, как запустить, демо-доступ двух пользователей, как запустить анализатор
- [x] обновить `docs/adr/README.md`: отметить выполненную обязательную часть
- [x] move this plan and the spec to `docs/plans/completed/` (перенос выполняет оркестратор после проверок)

## Post-Completion
*Items requiring manual intervention or external systems - no checkboxes, informational only*

**Manual verification** (эмулятор, API 34):
- вход `RUT / RUT`, перезапуск – сеанс сохранён; неверный пароль и пустые поля – разные сообщения (Ф1–Ф2)
- создать 5 заявок подряд: на 5-й ответ теряется, заявка остаётся «Ожидает отправки», затем становится «Доставлена»; дублей нет ни в истории, ни после нескольких опросов (Ф7–Ф8, Ф13)
- режим полёта → создать заявку → закрыть приложение → включить сеть → заявка доставлена (Ф9)
- адрес без номера дома → «Отклонена» с причиной (Ф10)
- дождаться смены статусов: уведомления по одному на переход, счётчик в каталоге уменьшается после прочтения, уведомления остаются после перезапуска (Ф12, Ф14–Ф16)
- выход → «Назад» не возвращает в каталог; вход `user2 / user2` – нет заявок и уведомлений `RUT` (Ф3, Ф17)
- поворот экрана на карточке услуги и в истории – состояние сохраняется (Ф5)

**External system updates**:
- запустить workflow CI на GitHub после push ветки `coursework` и убедиться, что он проходит
- подтвердить у преподавателя допущения (менять `FakeApi`, ручное описание зависимостей); при другом ответе – новый ADR вместо правки ADR-002/006
- обновить отчёт курсовой (Word): раздел о реализации этапа 4 и фактические показатели «было/стало»
