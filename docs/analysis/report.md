# Этап 1. Архитектурное исследование «Городских услуг»

## Главное

- **Циклов в импортах нет.** Цикл есть в потоке данных: экраны → `ServiceLocator` → `AppState` → экраны. Объект `AppState` читают 4 файла, пишут 2.
- **`ServiceLocator` – центр всей системы.** Fan-out = 8: он зависит от 6 пакетов. Fan-in = 6: к нему напрямую обращаются 4 из 5 экранов.
- **`Models.kt` – главная точка влияния.** От него напрямую зависят 10 файлов, транзитивно – 14 из 22 (64 %). `RequestResponse` одновременно серверный DTO, Room-сущность и модель экрана.
- **Доменный слой почти не используется.** `ServiceRequest` и `StatusRules` не используются нигде. Статус заявки ходит по приложению как `String`.
- **UI зависит от инфраструктуры.** Из 10 архитектурных правил нарушены 5, всего 10 нарушений: R1 ×4, R2 ×2, R4 ×1, R5 ×1, R10 ×2.
- **Тестируемость низкая.** У компонентов нет интерфейсов, кроме `CityApi`. Аналитика вызывает `android.util.Log` напрямую. Тесты затрагивают 5 файлов из 23.

## 1. Методика

Анализ делает скрипт [tools/arch/analyze.py](../../tools/arch/analyze.py). Ему нужна только стандартная библиотека Python.

```bash
python3 tools/arch/analyze.py
```

```bash
python3 tools/arch/analyze.py --strict
```

Первая команда записывает результаты в [docs/analysis/generated](generated/):

| Файл | Содержимое |
|---|---|
| [metrics.md](generated/metrics.md) | все таблицы и диаграммы |
| [graph.json](generated/graph.json) | граф и метрики в машинном виде |
| [files.mmd](generated/files.mmd), [packages.mmd](generated/packages.mmd), [layers.mmd](generated/layers.mmd), [state.mmd](generated/state.mmd) | Mermaid-диаграммы |

С флагом `--strict` скрипт возвращает код 1, если есть нарушения правил. Этот режим понадобится на этапе 4 как проверка в CI.

Как скрипт строит граф:

1. Разбирает `package`, `import` и верхнеуровневые объявления каждого `.kt`-файла из `app/src/main`.
2. Добавляет ребро «файл → файл», если файл импортирует символ другого файла.
3. Добавляет ребро для символа из того же пакета, если имя встречается в коде. Kotlin не требует импорта внутри пакета: например, `AppDatabase` использует `RequestDao` без импорта.
4. Перед поиском убирает комментарии, чтобы пояснения в коде не создавали ложных рёбер.
5. Собирает рёбра пакетов и слоёв из рёбер файлов.

Ограничения:

- Скрипт не разрешает типы. Он видит `AppState.services`, но не видит, что значение имеет тип `List<ServiceResponse>`.
- Поиск неиспользуемого кода сравнивает только имена. Результат нужно проверять вручную.
- Пакет считается модулем: в проекте один Gradle-модуль `:app`.

**Базовую сборку я не выполнил.** Из среды анализа Maven Central отвечает 403, поэтому плагин KSP 2.3.11 не загружается. Кроме того, локально нет SDK `android-37`. Соберите проект и запустите тесты в Android Studio:

```bash
./gradlew assembleDebug testDebugUnitTest --continue
```

По комментариям в коде `AnalyticsTrackerTest` падает всегда, а `FakeApiTest` зависит от порядка тестов. Это нужно подтвердить запуском.

## 2. Компоненты системы

| Компонент | Файлы | Ответственность | Строк |
|---|---|---|---|
| Точка входа | [MainActivity](../../app/src/main/kotlin/ru/course/cityservices/MainActivity.kt), [CityServicesApp](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt) | инициализация, навигация на строках, опрос сервера каждые 30 с | 109 |
| Сервис-локатор | [ServiceLocator](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt) | создание зависимостей, вход, каталог, отправка заявки, синхронизация, уведомления, аналитика | 169 |
| Глобальное состояние | [AppState](../../app/src/main/kotlin/ru/course/cityservices/state/AppState.kt) | сессия, каталог, выбранная услуга, ошибка, уведомления | 43 |
| Модели | [Models](../../app/src/main/kotlin/ru/course/cityservices/model/Models.kt) | `ServiceResponse`, `RequestResponse` (`@Entity`), `NotificationItem` | 27 |
| Домен | [DomainModels](../../app/src/main/kotlin/ru/course/cityservices/domain/DomainModels.kt), [RequestValidator](../../app/src/main/kotlin/ru/course/cityservices/domain/RequestValidator.kt) | статусы и переходы, валидация | 62 |
| Сеть | [CityApi](../../app/src/main/kotlin/ru/course/cityservices/network/CityApi.kt), [FakeApi](../../app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt) | интерфейс сервера и его имитация | 242 |
| Хранилище | [AppDatabase](../../app/src/main/kotlin/ru/course/cityservices/storage/AppDatabase.kt), [RequestDao](../../app/src/main/kotlin/ru/course/cityservices/storage/RequestDao.kt), [InstantConverter](../../app/src/main/kotlin/ru/course/cityservices/storage/InstantConverter.kt), [SessionStore](../../app/src/main/kotlin/ru/course/cityservices/storage/SessionStore.kt) | Room (заявки), DataStore (сессия) | 77 |
| Аналитика | [AnalyticsTracker](../../app/src/main/kotlin/ru/course/cityservices/analytic/AnalyticsTracker.kt) | запись событий в `Log` и в буфер | 15 |
| Экраны | [ui/screen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/) | 5 экранов, внутри 3 ViewModel | 657 |
| UI-компоненты и тема | [ui/component](../../app/src/main/kotlin/ru/course/cityservices/ui/component/), [ui/theme](../../app/src/main/kotlin/ru/course/cityservices/ui/theme/) | `ServiceCard`, `StatusBadge`, `CityServicesTheme` | 100 |
| Утилиты | [TimeFormat](../../app/src/main/kotlin/ru/course/cityservices/util/TimeFormat.kt) | относительное время | 22 |

## 3. Граф модулей

### 3.1. Граф пакетов

Число на стрелке – сколько разных символов пакет-источник берёт из пакета-цели. В узле – метрики Мартина: Ca (входящие связи), Ce (исходящие связи), I = Ce/(Ca+Ce).

```mermaid
flowchart TD
  analytic["analytic<br/>Ca=1 Ce=0 I=0.0"]
  app["app<br/>Ca=0 Ce=4 I=1.0"]
  core["core<br/>Ca=2 Ce=6 I=0.75"]
  domain["domain<br/>Ca=3 Ce=0 I=0.0"]
  model["model<br/>Ca=6 Ce=0 I=0.0"]
  network["network<br/>Ca=1 Ce=1 I=0.5"]
  state["state<br/>Ca=3 Ce=1 I=0.25"]
  storage["storage<br/>Ca=1 Ce=1 I=0.5"]
  ui_component["ui.component<br/>Ca=1 Ce=2 I=0.67"]
  ui_screen["ui.screen<br/>Ca=1 Ce=6 I=0.86"]
  ui_theme["ui.theme<br/>Ca=1 Ce=0 I=0.0"]
  util["util<br/>Ca=1 Ce=0 I=0.0"]
  app -->|1| core
  app -->|1| state
  app -->|5| ui_screen
  app -->|1| ui_theme
  core -->|1| analytic
  core -->|1| domain
  core -->|3| model
  core -->|2| network
  core -->|1| state
  core -->|2| storage
  network -->|2| model
  state -->|2| model
  storage -->|1| model
  ui_component -->|1| domain
  ui_component -->|1| model
  ui_screen -->|1| core
  ui_screen -->|1| domain
  ui_screen -->|2| model
  ui_screen -->|1| state
  ui_screen -->|2| ui_component
  ui_screen -->|1| util
```

### 3.2. Граф слоёв

Пакеты объединены в слои: `ui.*` → ui, `network` и `storage` → data.

```mermaid
flowchart TD
  app --> core
  app --> state
  app --> ui
  core --> data
  core --> domain
  core --> infra
  core --> model
  core --> state
  data --> model
  state --> model
  ui --> core
  ui --> domain
  ui --> model
  ui --> state
  ui --> util
```

Что видно на графе:

- **UI обходит слой логики.** Слой ui зависит от core и одновременно напрямую от state и model. У UI два источника данных: вызовы `ServiceLocator` и чтение `AppState`.
- **Домен – лист графа.** Слой domain ни от чего не зависит, но бизнес-логика `core` использует из него только `RequestValidator.validateComment`.
- **Все слои сходятся на model.** Модель – единственная общая точка для data, state, core и ui.

### 3.3. Метрики пакетов

A – доля абстрактных типов. D = |A + I − 1| – расстояние от главной последовательности: чем ближе к 0, тем лучше баланс устойчивости и абстрактности.

| Пакет | Ca | Ce | I | A | D | Фреймворки |
|---|---|---|---|---|---|---|
| model | 6 | 0 | 0.00 | 0.00 | **1.00** | **Room** |
| domain | 3 | 0 | 0.00 | 0.00 | 1.00 | – |
| state | 3 | 1 | 0.25 | 0.00 | **0.75** | **Compose Runtime**, Coroutines |
| core | 2 | 6 | 0.75 | 0.00 | 0.25 | Android SDK, Room |
| ui.screen | 1 | 6 | 0.86 | 0.00 | 0.14 | Compose, Lifecycle, Coroutines |
| storage | 1 | 1 | 0.50 | 0.40 | 0.10 | Room, DataStore, Android SDK |
| network | 1 | 1 | 0.50 | 0.33 | 0.17 | Android SDK (`Log`), Coroutines |
| analytic | 1 | 0 | 0.00 | 0.00 | 1.00 | Android SDK (`Log`) |

Выводы:

- **`model` находится в «зоне боли».** Пакет устойчивый (Ca = 6), конкретный (A = 0) и при этом зависит от Room. Любое изменение схемы БД доходит до сети и UI.
- **`state` зависит от Compose Runtime.** Состояние, которое читает бизнес-логика, построено на `mutableStateOf`. Поэтому `ServiceLocator` косвенно зависит от UI-фреймворка.
- **У `domain` D = 1.** Для доменного слоя это нормально: стабильный слой без абстракций. Проблема в другом: его почти не используют.
- **Принцип стабильных зависимостей (SDP) формально соблюдён.** Каждый пакет зависит от более стабильного. Причина – дерево зависимостей неглубокое, а не хорошая структура.

## 4. Граф импортов (файлы)

Красный – fan-in ≥ 5. Жёлтый – fan-out ≥ 6. Фиолетовый – глобальное состояние.

```mermaid
flowchart LR
  subgraph pkg_analytic["analytic"]
    AnalyticsTracker["AnalyticsTracker"]
  end
  subgraph pkg_app["app"]
    CityServicesApp["CityServicesApp"]
    MainActivity["MainActivity"]
  end
  subgraph pkg_core["core"]
    ServiceLocator["ServiceLocator"]
  end
  subgraph pkg_domain["domain"]
    DomainModels["DomainModels"]
    RequestValidator["RequestValidator"]
  end
  subgraph pkg_model["model"]
    Models["Models"]
  end
  subgraph pkg_network["network"]
    CityApi["CityApi"]
    FakeApi["FakeApi"]
  end
  subgraph pkg_state["state"]
    AppState["AppState"]
  end
  subgraph pkg_storage["storage"]
    AppDatabase["AppDatabase"]
    InstantConverter["InstantConverter"]
    RequestDao["RequestDao"]
    SessionStore["SessionStore"]
  end
  subgraph pkg_ui_component["ui.component"]
    ServiceCard["ServiceCard"]
    StatusBadge["StatusBadge"]
  end
  subgraph pkg_ui_screen["ui.screen"]
    LoginScreen["LoginScreen"]
    NotificationsScreen["NotificationsScreen"]
    RequestsScreen["RequestsScreen"]
    ServiceDetailScreen["ServiceDetailScreen"]
    ServicesScreen["ServicesScreen"]
  end
  subgraph pkg_ui_theme["ui.theme"]
    Theme["Theme"]
  end
  subgraph pkg_util["util"]
    TimeFormat["TimeFormat"]
  end
  CityServicesApp --> ServiceLocator
  CityServicesApp --> AppState
  CityServicesApp --> LoginScreen
  CityServicesApp --> NotificationsScreen
  CityServicesApp --> RequestsScreen
  CityServicesApp --> ServiceDetailScreen
  CityServicesApp --> ServicesScreen
  MainActivity --> CityServicesApp
  MainActivity --> ServiceLocator
  MainActivity --> Theme
  ServiceLocator --> AnalyticsTracker
  ServiceLocator --> RequestValidator
  ServiceLocator --> Models
  ServiceLocator --> CityApi
  ServiceLocator --> FakeApi
  ServiceLocator --> AppState
  ServiceLocator --> AppDatabase
  ServiceLocator --> SessionStore
  CityApi --> Models
  FakeApi --> Models
  FakeApi --> CityApi
  AppState --> Models
  AppDatabase --> Models
  AppDatabase --> InstantConverter
  AppDatabase --> RequestDao
  RequestDao --> Models
  ServiceCard --> Models
  StatusBadge --> DomainModels
  LoginScreen --> ServiceLocator
  NotificationsScreen --> AppState
  NotificationsScreen --> TimeFormat
  RequestsScreen --> ServiceLocator
  RequestsScreen --> DomainModels
  RequestsScreen --> Models
  RequestsScreen --> StatusBadge
  RequestsScreen --> TimeFormat
  ServiceDetailScreen --> ServiceLocator
  ServiceDetailScreen --> Models
  ServicesScreen --> ServiceLocator
  ServicesScreen --> Models
  ServicesScreen --> AppState
  ServicesScreen --> ServiceCard
  classDef hubIn fill:#fde2e1,stroke:#b42318,color:#000
  classDef hubOut fill:#fef0c7,stroke:#b54708,color:#000
  classDef state fill:#e9d7fe,stroke:#6941c6,color:#000
  class CityServicesApp hubOut
  class ServiceLocator hubOut
  class Models hubIn
  class AppState state
```

В графе 23 файла и 42 ребра.

### 4.1. Наиболее связанные компоненты

| Файл | Fan-in | Fan-out | Затронуто транзитивно | Почему важно |
|---|---|---|---|---|
| `Models` | **10** | 0 | **14 (64 %)** | одна модель на все слои |
| `ServiceLocator` | 6 | **8** | 6 (27 %) | знает обо всех; о нём знают все экраны |
| `CityServicesApp` | 1 | 7 | 1 | навигация, опрос сервера и логика выхода в одном Composable |
| `AppState` | 4 | 1 | 8 (36 %) | общее состояние, нет владельца |
| `CityApi` | 2 | 1 | 8 (36 %) | интерфейс отдаёт наружу Room-сущность |
| `RequestsScreen` | 1 | 5 | 2 | экран сам фильтрует данные, идёт в локатор, знает модель и домен |

«Затронуто транзитивно» – сколько файлов могут потребовать изменений, если изменить этот файл.

## 5. Циклические зависимости

**В импортах циклов нет** – ни на уровне файлов, ни на уровне пакетов и слоёв. Скрипт проверяет это алгоритмом Тарьяна.

**Цикл есть в потоке данных через глобальные объекты.** Сплошная стрелка – запись или вызов изменяющего метода. Пунктир – чтение.

```mermaid
flowchart LR
  AppState[("AppState")]
  SL[("ServiceLocator")]
  App["CityServicesApp"]
  Login["LoginScreen"]
  Services["ServicesScreen"]
  Requests["RequestsScreen"]
  Detail["ServiceDetailScreen"]
  Notif["NotificationsScreen"]
  App ==>|"restoreSession, refreshRequests, logout"| SL
  App ==>|"selectedService"| AppState
  AppState -.->|"isLoggedIn, selectedService"| App
  Login ==>|"login"| SL
  Services ==>|"loadServices"| SL
  Requests ==>|"loadLocalRequests, refreshRequests"| SL
  Detail ==>|"submitRequest"| SL
  SL ==>|"login, reset, services, lastError, notifications"| AppState
  AppState -.->|"isLoggedIn, userId"| SL
  AppState -.->|"services, notifications, username, lastError"| Services
  AppState -.->|"notifications"| Notif
  Notif ==>|"notification.isRead = true"| AppState
```

Последствия:

- **У полей нет одного владельца.** `selectedService` пишет `CityServicesApp` ([строка 62](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L62)). `lastError` пишет `ServiceLocator` в 4 местах ([99](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L99), [108](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L108), [192](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L192), [196](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L196)). `AppState` сбрасывает его в `login()` и `reset()`.
- **`lastError` общий для всех экранов.** Ошибка фонового опроса заявок появляется на экране каталога.
- **Состояние меняется в обход объекта.** `NotificationsScreen` меняет поле элемента списка: `notification.isRead = true` ([строка 66](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/NotificationsScreen.kt#L66)). `mutableStateListOf` это изменение не видит, поэтому счётчик непрочитанных не обновляется.
- **`ServiceLocator` неявно зависит от входа.** Он читает `AppState.userId`, который сам записал раньше. Порядок вызовов нигде не зафиксирован.

## 6. Распространение моделей данных

Ячейка – файлы пакета, которые используют модель.

| Модель | Объявлена | core | network | state | storage | ui.component | ui.screen | Пакетов |
|---|---|---|---|---|---|---|---|---|
| `ServiceResponse` | model | ServiceLocator | CityApi, FakeApi | AppState | | ServiceCard | ServiceDetailScreen, ServicesScreen | **5** |
| `RequestResponse` | model | ServiceLocator | CityApi, FakeApi | | AppDatabase, RequestDao | | RequestsScreen | **4** |
| `NotificationItem` | model | ServiceLocator | | AppState | | | | 2 |
| `RequestStatus` | domain | | | | | StatusBadge | RequestsScreen | 2 |
| `AuthResponse` | network | ServiceLocator¹ | FakeApi | | | | | 1 |
| `ServiceRequest` | domain | | | | | | | **0** |
| `SessionData` | storage | ServiceLocator¹ | | | | | | 0 |

¹ Тип не импортируется явно: значение приходит как результат вызова. Скрипт такие связи не видит.

Выводы:

- **`RequestResponse` проходит сеть → БД → UI без преобразований.** Это одновременно ответ сервера, `@Entity` для Room ([Models.kt:3–4](../../app/src/main/kotlin/ru/course/cityservices/model/Models.kt#L3)) и элемент списка на экране.
- **Статус – строка на всех уровнях.** В слове «Создана» 3 источника правды: `FakeApi` ([126](../../app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt#L126), [206](../../app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt#L206), [219](../../app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt#L219), порядок в `advanceStatuses`), `ServiceLocator` ([143](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L143)), `RequestStatus.title`. UI превращает строку в enum только для цвета ([StatusBadge.kt:21](../../app/src/main/kotlin/ru/course/cityservices/ui/component/StatusBadge.kt#L21)). Фильтр сравнивает строки ([RequestsScreen.kt:104](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/RequestsScreen.kt#L104)).
- **Доменная модель заявки `ServiceRequest` не используется**, а `createdAt` в ней имеет тип `Long`. В остальном коде это `Instant`.
- **Серверный DTO хранится в глобальном состоянии.** `AppState.services` содержит `ServiceResponse`.

## 7. Зависимости UI от инфраструктуры

| Экран | От чего зависит | Строки | Что делает |
|---|---|---|---|
| [LoginScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/LoginScreen.kt#L38) | `ServiceLocator` | 38 | ViewModel только передаёт вызов в локатор; состояние экрана хранится в Composable |
| [ServicesScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServicesScreen.kt#L59) | `ServiceLocator`, `AppState` | 43, 59, 64, 65, 75, 106 | загружает каталог из `LaunchedEffect`, читает 4 поля `AppState` |
| [ServicesScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServicesScreen.kt#L149) | `ServiceLocator.analytics` | 149 | вызывает аналитику прямо в обработчике клика |
| [ServiceDetailScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServiceDetailScreen.kt#L104) | `ServiceLocator` | 104 | ViewModel нет: корутина запускается в `rememberCoroutineScope` и отменяется при уходе с экрана |
| [RequestsScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/RequestsScreen.kt#L57) | `ServiceLocator` | 57, 60, 62 | ViewModel вызывает синхронизацию с сервером |
| [NotificationsScreen](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/NotificationsScreen.kt#L47) | `AppState` | 47, 66 | читает и меняет глобальный список |
| [CityServicesApp](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L43) | `ServiceLocator`, `AppState` | 35, 43–49, 62, 68 | опрос сервера в бесконечном цикле внутри композиции, аргументы навигации через `AppState` |

Бизнес-правила тоже разбросаны по UI:

- Проверка комментария есть в `ServiceDetailScreen` ([96](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServiceDetailScreen.kt#L96)) и в `RequestValidator` ([7](../../app/src/main/kotlin/ru/course/cityservices/domain/RequestValidator.kt#L7)). Правила разные: «не пусто» против «≥ 10 символов».
- Проверку пустых полей входа делает `LoginScreen`.

## 8. Места с большим радиусом изменений

Сценарии посчитаны по графу и проверены по коду.

| Изменение | Затронутые файлы | Пакетов | Почему так много |
|---|---|---|---|
| Сделать статус enum вместо `String` | Models, AppDatabase (+ миграция), FakeApi, ServiceLocator, RequestsScreen, StatusBadge | 6 | статус-строка проходит все слои |
| Заменить `FakeApi` на Retrofit с другими именами полей | Models, AppDatabase (+ миграция), RequestDao, CityApi, ServiceLocator, AppState, ServiceCard, ServiceDetailScreen, ServicesScreen, RequestsScreen | 7 | DTO – это и Room-сущность, и модель UI |
| Добавить поле в ответ сервера о заявке | Models, AppDatabase (+ миграция), FakeApi (6 конструкторов), ServiceLocator | 4 | схема БД меняется, даже если поле не нужно хранить |
| Передать новый аргумент на экран | CityServicesApp, AppState, экран | 3 | аргументы навигации живут в глобальном состоянии |
| Заменить аналитику (например, на Firebase) | AnalyticsTracker, ServiceLocator, ServicesScreen | 3 | нет интерфейса; UI вызывает трекер напрямую |
| Подменить зависимость в тесте экрана | невозможно без правки `ServiceLocator` | – | `object` с `lateinit`, нет конструкторов с зависимостями |

## 9. Архитектурные проверки

Скрипт проверяет 10 правил. Это правила для любой слоистой архитектуры, а не для конкретного шаблона.

| Правило | Описание | Нарушений |
|---|---|---|
| R1 | UI не обращается к сервис-локатору | **4** |
| R2 | UI не читает и не пишет глобальное состояние | **2** |
| R3 | UI не зависит от сети и хранилища | 0 |
| R4 | UI не вызывает аналитику напрямую | **1** |
| R5 | Модели не зависят от фреймворков хранения | **1** |
| R6 | Домен не зависит от Android и других слоёв | 0 |
| R7 | Сеть не отдаёт Room-сущности наружу | 0¹ |
| R8 | Бизнес-логика не зависит от Compose | 0¹ |
| R9 | Нет циклов между пакетами | 0 |
| R10 | Нет глобального изменяемого состояния | **2** |

¹ Правило проверяет только прямой импорт. Косвенно оба правила нарушены. `CityApi` возвращает `RequestResponse` с аннотацией `@Entity`. `ServiceLocator` пишет в `AppState`, а `AppState` построен на Compose Runtime. Эти нарушения закроет правило R5 и уход от `AppState`.

Список нарушений с номерами строк – в [generated/metrics.md](generated/metrics.md#архитектурные-правила).

### 9.1. Проблемы, которые граф не показывает

Эти находки сделаны чтением кода.

| № | Проблема | Где | Следствие |
|---|---|---|---|
| П1 | Локальная заявка получает `id = currentTimeMillis()` | [ServiceLocator.kt:140](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L140) | `FakeApi` каждый 5-й раз принимает заявку, но не отвечает. После синхронизации появляется дубль |
| П2 | Нет повторной отправки | [ServiceLocator.kt:134–153](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L134) | локальная заявка навсегда остаётся «Создана» |
| П3 | История читается без фильтра по пользователю | [ServiceLocator.kt:204](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L204) | видны заявки всех пользователей устройства; `forUser()` не используется |
| П4 | Адрес не проверяется | [ServiceLocator.kt:115](../../app/src/main/kotlin/ru/course/cityservices/core/ServiceLocator.kt#L115) | можно отправить заявку без адреса |
| П5 | Опрос сервера в `LaunchedEffect` корневого Composable | [CityServicesApp.kt:43](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L43) | жизненный цикл опроса привязан к UI; уведомления пропадают при перезапуске |
| П6 | Запись состояния во время композиции | [CityServicesApp.kt:84](../../app/src/main/kotlin/ru/course/cityservices/CityServicesApp.kt#L84) | лишняя рекомпозиция, риск цикла |
| П7 | Уведомления только в памяти, `isRead` – изменяемое поле | [Models.kt](../../app/src/main/kotlin/ru/course/cityservices/model/Models.kt), [NotificationsScreen.kt:66](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/NotificationsScreen.kt#L66) | счётчик не обновляется; данные теряются при выходе |
| П8 | `LazyColumn` без `key` | [NotificationsScreen.kt:61](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/NotificationsScreen.kt#L61), [RequestsScreen.kt:133](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/RequestsScreen.kt#L133), [ServicesScreen.kt:143](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServicesScreen.kt#L143) | лишние перерисовки, потеря состояния элементов |
| П9 | Фильтрация и сортировка в теле композиции | [RequestsScreen.kt:103–105](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/RequestsScreen.kt#L103) | работа повторяется при каждой рекомпозиции |
| П10 | Неизвестный статус молча окрашивается в красный | [StatusBadge.kt:29](../../app/src/main/kotlin/ru/course/cityservices/ui/component/StatusBadge.kt#L29) | ошибка контракта с сервером не видна |
| П11 | Счётчик сбоев `FakeApi` общий для всех методов | [FakeApi.kt:24](../../app/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt#L24) | сбой зависит от порядка вызовов; тесты зависят друг от друга |
| П12 | Аналитика пишет в `android.util.Log` | [AnalyticsTracker.kt:12](../../app/src/main/kotlin/ru/course/cityservices/analytic/AnalyticsTracker.kt#L12) | компонент нельзя проверить JVM-тестом |

### 9.2. Неиспользуемый код

| Символ | Где | Комментарий |
|---|---|---|
| `ServicesViewModel` | [ServicesScreen.kt:36](../../app/src/main/kotlin/ru/course/cityservices/ui/screen/ServicesScreen.kt#L36) | экран загружает каталог сам, мимо ViewModel |
| `ServiceRequest`, `StatusRules` | [DomainModels.kt:36](../../app/src/main/kotlin/ru/course/cityservices/domain/DomainModels.kt#L36), [48](../../app/src/main/kotlin/ru/course/cityservices/domain/DomainModels.kt#L48) | доменные правила есть, но к ним никто не обращается |
| `RequestValidator.validate` | [RequestValidator.kt:24](../../app/src/main/kotlin/ru/course/cityservices/domain/RequestValidator.kt#L24) | используется только в тестах |
| `AppState.newUserId` | [AppState.kt:25](../../app/src/main/kotlin/ru/course/cityservices/state/AppState.kt#L25) | второй механизм состояния (`StateFlow`) рядом с Compose State |
| `RequestDao.forUser` | [RequestDao.kt:22](../../app/src/main/kotlin/ru/course/cityservices/storage/RequestDao.kt#L22) | см. П3 |
| `AnalyticsTracker.recentEvents` | [AnalyticsTracker.kt:17](../../app/src/main/kotlin/ru/course/cityservices/analytic/AnalyticsTracker.kt#L17) | буфер событий никто не читает |

### 9.3. Тестируемость

| Тест | Что проверяет | Состояние |
|---|---|---|
| `RequestValidatorTest` | `RequestValidator`, `RequestStatus` | чистые функции, тест изолирован |
| `TimeFormatTest` | `TimeFormat` | время передаётся аргументом, тест изолирован |
| `FakeApiTest` | `FakeApi` | зависит от общего счётчика и порядка тестов (П11) |
| `AnalyticsTrackerTest` | `AnalyticsTracker` | падает: `Log` не замокан (П12) |

Без тестов остаются `ServiceLocator` (вся бизнес-логика), синхронизация, ViewModel и навигация. Тесты к ним нельзя написать без изменения архитектуры: зависимости создаются внутри `object`.

## 10. Связь с этапом 2

Каждая группа находок – вход для одного ADR.

| Находка | Раздел | ADR |
|---|---|---|
| Одна модель на все слои, `model` → Room, статус-строка, id как `Long` | 3.3, 6, 8 | [ADR-001. Антикоррупционный слой и типизированные модели](../adr/ADR-001-layered-models.md) |
| `ServiceLocator` и `AppState.userId` живут дольше сессии, нет интерфейсов, П3, П12 | 4.1, 5, 9.3 | [ADR-002. Скоупы зависимостей](../adr/ADR-002-dependency-scopes.md) |
| Несколько источников и писателей для заявок, ошибки-строки, П3, П4 | 4.1, 9.1 | [ADR-003. Offline-first слой данных](../adr/ADR-003-offline-first-data-layer.md) |
| Цикл через `AppState`, невозможные состояния экрана, П7–П9 | 5, 7 | [ADR-004. Состояние экранов](../adr/ADR-004-screen-state-udf.md) |
| Экран и сессия синхронизируются вручную в 3 местах, П6 | 7, 8 | [ADR-005. Навигация как функция состояния сессии](../adr/ADR-005-session-driven-navigation.md) |
| Дубли и потеря заявок при сбое сети, П1, П2, П11 | 9.1 | [ADR-006. Доставка заявок](../adr/ADR-006-offline-request-outbox.md) |
| Опрос в Composable, уведомления в памяти и без атомарности, П5, П7 | 5, 9.1 | [ADR-007. Обновление статусов](../adr/ADR-007-status-sync-and-notifications.md) |
| Все правила R1–R10 | 9 | [ADR-008. Модули и фитнес-функции](../adr/ADR-008-modularization.md) |

На этапе 4 команда `python3 tools/arch/analyze.py --strict` должна завершаться с кодом 0.
