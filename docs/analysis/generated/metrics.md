# Результаты анализа (сгенерировано)

Файл создаёт `tools/arch/analyze.py`. Не редактируйте его вручную.

## Граф модулей

```mermaid
flowchart TD
  _app[":app<br/>файлов=8 Ca=0 Ce=7 I=1.0"]
  _core_domain[":core:domain<br/>файлов=16 Ca=7 Ce=0 I=0.0"]
  _core_data[":core:data<br/>файлов=32 Ca=1 Ce=1 I=0.5"]
  _core_designsystem[":core:designsystem<br/>файлов=6 Ca=5 Ce=1 I=0.17"]
  _feature_auth[":feature:auth<br/>файлов=4 Ca=1 Ce=2 I=0.67"]
  _feature_catalog[":feature:catalog<br/>файлов=10 Ca=1 Ce=2 I=0.67"]
  _feature_requests[":feature:requests<br/>файлов=6 Ca=1 Ce=2 I=0.67"]
  _feature_notifications[":feature:notifications<br/>файлов=5 Ca=1 Ce=2 I=0.67"]
  _app --> _core_domain
  _app --> _core_data
  _app --> _core_designsystem
  _app --> _feature_auth
  _app --> _feature_catalog
  _app --> _feature_requests
  _app --> _feature_notifications
  _core_data --> _core_domain
  _core_designsystem --> _core_domain
  _feature_auth --> _core_domain
  _feature_auth --> _core_designsystem
  _feature_catalog --> _core_domain
  _feature_catalog --> _core_designsystem
  _feature_requests --> _core_domain
  _feature_requests --> _core_designsystem
  _feature_notifications --> _core_domain
  _feature_notifications --> _core_designsystem
  classDef bad fill:#fde2e1,stroke:#b42318,color:#000
```

Граф построен по `build.gradle.kts`. Жирная стрелка – `api`, обычная – `implementation`. Красный – модуль с запрещённой зависимостью.

## Метрики модулей

Ca – сколько модулей зависят от модуля, Ce – от скольких модулей зависит он, I = Ce/(Ca+Ce).

| Модуль | Слой | Файлов | Строк | Ca | Ce | I | Зависит от |
|---|---|---|---|---|---|---|---|
| `:app` | app | 8 | 334 | 0 | 7 | 1.0 | `:core:domain` (implementation), `:core:data` (implementation), `:core:designsystem` (implementation), `:feature:auth` (implementation), `:feature:catalog` (implementation), `:feature:requests` (implementation), `:feature:notifications` (implementation) |
| `:core:domain` | domain | 16 | 290 | 7 | 0 | 0.0 | – |
| `:core:data` | data | 32 | 1362 | 1 | 1 | 0.5 | `:core:domain` (implementation) |
| `:core:designsystem` | ui | 6 | 202 | 5 | 1 | 0.17 | `:core:domain` (implementation) |
| `:feature:auth` | ui | 4 | 217 | 1 | 2 | 0.67 | `:core:domain` (implementation), `:core:designsystem` (implementation) |
| `:feature:catalog` | ui | 10 | 668 | 1 | 2 | 0.67 | `:core:domain` (implementation), `:core:designsystem` (implementation) |
| `:feature:requests` | ui | 6 | 331 | 1 | 2 | 0.67 | `:core:domain` (implementation), `:core:designsystem` (implementation) |
| `:feature:notifications` | ui | 5 | 191 | 1 | 2 | 0.67 | `:core:domain` (implementation), `:core:designsystem` (implementation) |

## Код между модулями

Какие символы модуль-источник берёт из модуля-цели (по импортам).

| Из | В | Символов | Символы |
|---|---|---|---|
| `:app` | `:core:data` | 1 | DataGraph |
| `:app` | `:core:designsystem` | 1 | CityServicesTheme |
| `:app` | `:core:domain` | 12 | Analytics, AnalyticsEvent, CatalogRepository, ErrorSource, LoginUseCase, NotificationRepository, RequestRepository, RequestSync, ServiceId, Session, SessionRepository, SubmitRequestUseCase |
| `:app` | `:feature:auth` | 2 | LoginRoute, LoginViewModel |
| `:app` | `:feature:catalog` | 5 | Catalog, CatalogViewModel, ServiceDetail, ServiceDetailViewModel, catalogScreens |
| `:app` | `:feature:notifications` | 3 | Notifications, NotificationsViewModel, notificationsScreen |
| `:app` | `:feature:requests` | 3 | Requests, RequestsViewModel, requestsScreen |
| `:core:data` | `:core:domain` | 27 | Analytics, AnalyticsEvent, CatalogRepository, CatalogState, CityService, DataError, DeliveryState, ErrorSource, LoginError, Notification, NotificationId, NotificationRepository … |
| `:core:designsystem` | `:core:domain` | 6 | DataError, DeliveryState, LoginError, RequestStatus, RequestValidator, ValidationError |
| `:feature:auth` | `:core:designsystem` | 1 | ErrorTexts |
| `:feature:auth` | `:core:domain` | 4 | LoginError, LoginUseCase, Outcome, Session |
| `:feature:catalog` | `:core:designsystem` | 3 | CenteredBox, ErrorTexts, RetryMessage |
| `:feature:catalog` | `:core:domain` | 14 | Analytics, AnalyticsEvent, CatalogRepository, CatalogState, CityService, DataError, NotificationRepository, Outcome, RequestDraft, RequestId, ServiceId, SessionRepository … |
| `:feature:notifications` | `:core:designsystem` | 3 | CenteredBox, StatusTexts, TimeFormat |
| `:feature:notifications` | `:core:domain` | 4 | Notification, NotificationId, NotificationRepository, RequestStatus |
| `:feature:requests` | `:core:designsystem` | 6 | CenteredBox, DeliveryBadge, ErrorTexts, StatusBadge, StatusTexts, TimeFormat |
| `:feature:requests` | `:core:domain` | 9 | DataError, DeliveryState, RequestId, RequestRepository, RequestStatus, RequestSync, ServerRequestId, ServiceRequest, SyncStatus |

## Граф файлов

```mermaid
flowchart LR
  subgraph mod__app[":app"]
    CityServicesApplication["CityServicesApplication"]
    MainActivity["MainActivity"]
    AppGraph["AppGraph"]
    SessionManager["SessionManager"]
    SessionState["SessionState"]
    UserGraph["UserGraph"]
    CityServicesRoot["CityServicesRoot"]
    SessionNavHost["SessionNavHost"]
  end
  subgraph mod__core_data[":core:data"]
    LogcatAnalytics["LogcatAnalytics"]
    CatalogRepositoryImpl["CatalogRepositoryImpl"]
    DataErrors["DataErrors"]
    DataGraph["DataGraph"]
    RoomNotificationRepository["RoomNotificationRepository"]
    RoomRequestRepository["RoomRequestRepository"]
    SessionRepositoryImpl["SessionRepositoryImpl"]
    CityWorkerFactory["CityWorkerFactory"]
    OutboxReconciler["OutboxReconciler"]
    OutboxScheduler["OutboxScheduler"]
    OutboxSender["OutboxSender"]
    OutboxWorker["OutboxWorker"]
    PollingPolicy["PollingPolicy"]
    PollingUpdatesSource["PollingUpdatesSource"]
    RequestSyncImpl["RequestSyncImpl"]
    RequestUpdatesSource["RequestUpdatesSource"]
    CityApi["CityApi"]
    FakeApi["FakeApi"]
    NetworkMappers["NetworkMappers"]
    ApiError["ApiError"]
    AuthDto["AuthDto"]
    CreateRequestDto["CreateRequestDto"]
    RequestDto["RequestDto"]
    ServiceDto["ServiceDto"]
    AppDatabase["AppDatabase"]
    NotificationDao["NotificationDao"]
    NotificationEntity["NotificationEntity"]
    RequestDao["RequestDao"]
    RequestEntity["RequestEntity"]
    SessionStore["SessionStore"]
    StorageMappers["StorageMappers"]
    TransactionRunner["TransactionRunner"]
  end
  subgraph mod__core_designsystem[":core:designsystem"]
    Placeholders["Placeholders"]
    StatusBadge["StatusBadge"]
    ErrorTexts["ErrorTexts"]
    StatusTexts["StatusTexts"]
    Theme["Theme"]
    TimeFormat["TimeFormat"]
  end
  subgraph mod__core_domain[":core:domain"]
    AnalyticsEvent["AnalyticsEvent"]
    Errors["Errors"]
    Outcome["Outcome"]
    Repositories["Repositories"]
    RequestStatus["RequestStatus"]
    RequestSync["RequestSync"]
    RequestValidator["RequestValidator"]
    CatalogState["CatalogState"]
    CityService["CityService"]
    DeliveryState["DeliveryState"]
    Ids["Ids"]
    Notification["Notification"]
    ServiceRequest["ServiceRequest"]
    Session["Session"]
    LoginUseCase["LoginUseCase"]
    SubmitRequestUseCase["SubmitRequestUseCase"]
  end
  subgraph mod__feature_auth[":feature:auth"]
    LoginRoute["LoginRoute"]
    LoginScreen["LoginScreen"]
    LoginUiState["LoginUiState"]
    LoginViewModel["LoginViewModel"]
  end
  subgraph mod__feature_catalog[":feature:catalog"]
    CatalogNavigation["CatalogNavigation"]
    CatalogRoute["CatalogRoute"]
    CatalogScreen["CatalogScreen"]
    CatalogUiState["CatalogUiState"]
    CatalogViewModel["CatalogViewModel"]
    ServiceCard["ServiceCard"]
    ServiceDetailRoute["ServiceDetailRoute"]
    ServiceDetailScreen["ServiceDetailScreen"]
    ServiceDetailUiState["ServiceDetailUiState"]
    ServiceDetailViewModel["ServiceDetailViewModel"]
  end
  subgraph mod__feature_notifications[":feature:notifications"]
    NotificationsNavigation["NotificationsNavigation"]
    NotificationsRoute["NotificationsRoute"]
    NotificationsScreen["NotificationsScreen"]
    NotificationsUiState["NotificationsUiState"]
    NotificationsViewModel["NotificationsViewModel"]
  end
  subgraph mod__feature_requests[":feature:requests"]
    RequestsNavigation["RequestsNavigation"]
    RequestsRoute["RequestsRoute"]
    RequestsScreen["RequestsScreen"]
    RequestsUiState["RequestsUiState"]
    RequestsViewModel["RequestsViewModel"]
    StatusFilter["StatusFilter"]
  end
  CityServicesApplication --> AppGraph
  MainActivity --> CityServicesApplication
  MainActivity --> AppGraph
  MainActivity --> SessionState
  MainActivity --> CityServicesRoot
  MainActivity --> Theme
  AppGraph --> SessionManager
  AppGraph --> UserGraph
  AppGraph --> DataGraph
  AppGraph --> Session
  AppGraph --> LoginUseCase
  AppGraph --> LoginViewModel
  SessionManager --> SessionState
  SessionManager --> UserGraph
  SessionManager --> Repositories
  SessionManager --> Session
  SessionState --> UserGraph
  UserGraph --> AnalyticsEvent
  UserGraph --> Repositories
  UserGraph --> RequestSync
  UserGraph --> Ids
  UserGraph --> Session
  UserGraph --> SubmitRequestUseCase
  UserGraph --> CatalogViewModel
  UserGraph --> ServiceDetailViewModel
  UserGraph --> NotificationsViewModel
  UserGraph --> RequestsViewModel
  CityServicesRoot --> AppGraph
  CityServicesRoot --> SessionState
  CityServicesRoot --> SessionNavHost
  CityServicesRoot --> LoginRoute
  SessionNavHost --> UserGraph
  SessionNavHost --> CatalogNavigation
  SessionNavHost --> NotificationsNavigation
  SessionNavHost --> RequestsNavigation
  LogcatAnalytics --> AnalyticsEvent
  CatalogRepositoryImpl --> DataErrors
  CatalogRepositoryImpl --> CityApi
  CatalogRepositoryImpl --> NetworkMappers
  CatalogRepositoryImpl --> Errors
  CatalogRepositoryImpl --> Outcome
  CatalogRepositoryImpl --> Repositories
  CatalogRepositoryImpl --> CatalogState
  CatalogRepositoryImpl --> CityService
  CatalogRepositoryImpl --> Ids
  DataErrors --> Errors
  DataGraph --> LogcatAnalytics
  DataGraph --> CatalogRepositoryImpl
  DataGraph --> RoomNotificationRepository
  DataGraph --> RoomRequestRepository
  DataGraph --> SessionRepositoryImpl
  DataGraph --> CityWorkerFactory
  DataGraph --> OutboxReconciler
  DataGraph --> OutboxScheduler
  DataGraph --> OutboxSender
  DataGraph --> PollingPolicy
  DataGraph --> PollingUpdatesSource
  DataGraph --> RequestSyncImpl
  DataGraph --> CityApi
  DataGraph --> FakeApi
  DataGraph --> AppDatabase
  DataGraph --> SessionStore
  DataGraph --> TransactionRunner
  DataGraph --> AnalyticsEvent
  DataGraph --> Repositories
  DataGraph --> RequestSync
  DataGraph --> Ids
  RoomNotificationRepository --> NotificationDao
  RoomNotificationRepository --> StorageMappers
  RoomNotificationRepository --> Repositories
  RoomNotificationRepository --> Ids
  RoomNotificationRepository --> Notification
  RoomRequestRepository --> OutboxScheduler
  RoomRequestRepository --> RequestDao
  RoomRequestRepository --> StorageMappers
  RoomRequestRepository --> Repositories
  RoomRequestRepository --> Ids
  RoomRequestRepository --> ServiceRequest
  SessionRepositoryImpl --> DataErrors
  SessionRepositoryImpl --> CityApi
  SessionRepositoryImpl --> NetworkMappers
  SessionRepositoryImpl --> SessionStore
  SessionRepositoryImpl --> AnalyticsEvent
  SessionRepositoryImpl --> Errors
  SessionRepositoryImpl --> Outcome
  SessionRepositoryImpl --> Repositories
  SessionRepositoryImpl --> Session
  CityWorkerFactory --> OutboxSender
  CityWorkerFactory --> OutboxWorker
  OutboxReconciler --> OutboxScheduler
  OutboxReconciler --> RequestDao
  OutboxReconciler --> Ids
  OutboxScheduler --> OutboxWorker
  OutboxSender --> CityApi
  OutboxSender --> ApiError
  OutboxSender --> CreateRequestDto
  OutboxSender --> RequestDao
  OutboxSender --> RequestEntity
  OutboxSender --> AnalyticsEvent
  OutboxSender --> Repositories
  OutboxSender --> DeliveryState
  OutboxSender --> Ids
  OutboxWorker --> OutboxSender
  PollingPolicy --> RequestEntity
  PollingPolicy --> RequestStatus
  PollingPolicy --> DeliveryState
  PollingUpdatesSource --> DataErrors
  PollingUpdatesSource --> PollingPolicy
  PollingUpdatesSource --> RequestUpdatesSource
  PollingUpdatesSource --> CityApi
  PollingUpdatesSource --> RequestDto
  PollingUpdatesSource --> RequestSync
  PollingUpdatesSource --> Ids
  RequestSyncImpl --> RequestUpdatesSource
  RequestSyncImpl --> NetworkMappers
  RequestSyncImpl --> RequestDto
  RequestSyncImpl --> NotificationDao
  RequestSyncImpl --> NotificationEntity
  RequestSyncImpl --> RequestDao
  RequestSyncImpl --> RequestEntity
  RequestSyncImpl --> TransactionRunner
  RequestSyncImpl --> AnalyticsEvent
  RequestSyncImpl --> Outcome
  RequestSyncImpl --> RequestStatus
  RequestSyncImpl --> RequestSync
  RequestSyncImpl --> DeliveryState
  RequestSyncImpl --> Ids
  RequestUpdatesSource --> RequestDto
  RequestUpdatesSource --> RequestSync
  CityApi --> AuthDto
  CityApi --> CreateRequestDto
  CityApi --> RequestDto
  CityApi --> ServiceDto
  FakeApi --> CityApi
  FakeApi --> ApiError
  FakeApi --> AuthDto
  FakeApi --> CreateRequestDto
  FakeApi --> RequestDto
  FakeApi --> ServiceDto
  NetworkMappers --> AuthDto
  NetworkMappers --> ServiceDto
  NetworkMappers --> AnalyticsEvent
  NetworkMappers --> Errors
  NetworkMappers --> Outcome
  NetworkMappers --> RequestStatus
  NetworkMappers --> CityService
  NetworkMappers --> Ids
  NetworkMappers --> Session
  AppDatabase --> NotificationDao
  AppDatabase --> NotificationEntity
  AppDatabase --> RequestDao
  AppDatabase --> RequestEntity
  NotificationDao --> NotificationEntity
  NotificationEntity --> RequestEntity
  RequestDao --> RequestEntity
  SessionStore --> Ids
  SessionStore --> Session
  StorageMappers --> NotificationEntity
  StorageMappers --> RequestEntity
  StorageMappers --> RequestStatus
  StorageMappers --> DeliveryState
  StorageMappers --> Ids
  StorageMappers --> Notification
  StorageMappers --> ServiceRequest
  TransactionRunner --> AppDatabase
  StatusBadge --> StatusTexts
  StatusBadge --> Theme
  StatusBadge --> RequestStatus
  StatusBadge --> DeliveryState
  ErrorTexts --> Errors
  ErrorTexts --> RequestValidator
  StatusTexts --> RequestStatus
  StatusTexts --> DeliveryState
  AnalyticsEvent --> RequestStatus
  AnalyticsEvent --> Ids
  Repositories --> Errors
  Repositories --> Outcome
  Repositories --> CatalogState
  Repositories --> CityService
  Repositories --> Ids
  Repositories --> Notification
  Repositories --> ServiceRequest
  Repositories --> Session
  RequestSync --> Errors
  RequestValidator --> Errors
  CatalogState --> Errors
  CatalogState --> CityService
  CityService --> Ids
  Notification --> RequestStatus
  Notification --> Ids
  ServiceRequest --> RequestStatus
  ServiceRequest --> DeliveryState
  ServiceRequest --> Ids
  Session --> Ids
  LoginUseCase --> Errors
  LoginUseCase --> Outcome
  LoginUseCase --> Repositories
  LoginUseCase --> Session
  SubmitRequestUseCase --> AnalyticsEvent
  SubmitRequestUseCase --> Errors
  SubmitRequestUseCase --> Outcome
  SubmitRequestUseCase --> Repositories
  SubmitRequestUseCase --> RequestValidator
  SubmitRequestUseCase --> Ids
  SubmitRequestUseCase --> ServiceRequest
  LoginRoute --> LoginScreen
  LoginRoute --> LoginViewModel
  LoginScreen --> ErrorTexts
  LoginScreen --> LoginUiState
  LoginUiState --> Errors
  LoginUiState --> Outcome
  LoginUiState --> Session
  LoginViewModel --> LoginUseCase
  LoginViewModel --> LoginUiState
  CatalogNavigation --> Ids
  CatalogNavigation --> CatalogRoute
  CatalogNavigation --> ServiceDetailRoute
  CatalogRoute --> Ids
  CatalogRoute --> CatalogScreen
  CatalogRoute --> CatalogViewModel
  CatalogScreen --> Placeholders
  CatalogScreen --> ErrorTexts
  CatalogScreen --> Errors
  CatalogScreen --> CityService
  CatalogScreen --> CatalogUiState
  CatalogScreen --> ServiceCard
  CatalogUiState --> Errors
  CatalogUiState --> CatalogState
  CatalogUiState --> CityService
  CatalogViewModel --> AnalyticsEvent
  CatalogViewModel --> Errors
  CatalogViewModel --> Outcome
  CatalogViewModel --> Repositories
  CatalogViewModel --> Ids
  CatalogViewModel --> CatalogUiState
  ServiceCard --> CityService
  ServiceDetailRoute --> ServiceDetailScreen
  ServiceDetailRoute --> ServiceDetailUiState
  ServiceDetailRoute --> ServiceDetailViewModel
  ServiceDetailScreen --> Placeholders
  ServiceDetailScreen --> ErrorTexts
  ServiceDetailScreen --> Errors
  ServiceDetailScreen --> ServiceDetailUiState
  ServiceDetailUiState --> Errors
  ServiceDetailUiState --> Outcome
  ServiceDetailUiState --> CityService
  ServiceDetailUiState --> Ids
  ServiceDetailViewModel --> Repositories
  ServiceDetailViewModel --> CatalogState
  ServiceDetailViewModel --> Ids
  ServiceDetailViewModel --> ServiceRequest
  ServiceDetailViewModel --> SubmitRequestUseCase
  ServiceDetailViewModel --> ServiceDetailUiState
  NotificationsNavigation --> NotificationsRoute
  NotificationsRoute --> NotificationsScreen
  NotificationsRoute --> NotificationsViewModel
  NotificationsScreen --> Placeholders
  NotificationsScreen --> TimeFormat
  NotificationsScreen --> Ids
  NotificationsScreen --> NotificationsUiState
  NotificationsUiState --> StatusTexts
  NotificationsUiState --> RequestStatus
  NotificationsUiState --> Ids
  NotificationsUiState --> Notification
  NotificationsViewModel --> Repositories
  NotificationsViewModel --> Ids
  NotificationsViewModel --> NotificationsUiState
  RequestsNavigation --> RequestsRoute
  RequestsRoute --> RequestsScreen
  RequestsRoute --> RequestsViewModel
  RequestsScreen --> Placeholders
  RequestsScreen --> StatusBadge
  RequestsScreen --> ErrorTexts
  RequestsScreen --> TimeFormat
  RequestsScreen --> Errors
  RequestsScreen --> RequestsUiState
  RequestsScreen --> StatusFilter
  RequestsUiState --> Errors
  RequestsUiState --> RequestStatus
  RequestsUiState --> RequestSync
  RequestsUiState --> DeliveryState
  RequestsUiState --> Ids
  RequestsUiState --> ServiceRequest
  RequestsUiState --> StatusFilter
  RequestsViewModel --> Repositories
  RequestsViewModel --> RequestSync
  RequestsViewModel --> RequestsUiState
  RequestsViewModel --> StatusFilter
  StatusFilter --> StatusTexts
  StatusFilter --> RequestStatus
  StatusFilter --> DeliveryState
  StatusFilter --> ServiceRequest
  classDef hubIn fill:#fde2e1,stroke:#b42318,color:#000
  classDef hubOut fill:#fef0c7,stroke:#b54708,color:#000
  classDef state fill:#e9d7fe,stroke:#6941c6,color:#000
  class AppGraph hubOut
  class UserGraph hubOut
  class CatalogRepositoryImpl hubOut
  class DataGraph hubOut
  class RoomRequestRepository hubOut
  class SessionRepositoryImpl hubOut
  class OutboxSender hubOut
  class PollingUpdatesSource hubOut
  class RequestSyncImpl hubOut
  class FakeApi hubOut
  class NetworkMappers hubOut
  class StorageMappers hubOut
  class Repositories hubOut
  class SubmitRequestUseCase hubOut
  class CatalogScreen hubOut
  class CatalogViewModel hubOut
  class ServiceDetailViewModel hubOut
  class RequestsScreen hubOut
  class RequestsUiState hubOut
  class CityApi hubIn
  class RequestDto hubIn
  class RequestDao hubIn
  class RequestEntity hubIn
  class AnalyticsEvent hubIn
  class Errors hubIn
  class Outcome hubIn
  class RequestStatus hubIn
  class RequestSync hubIn
  class CityService hubIn
  class DeliveryState hubIn
  class Ids hubIn
  class ServiceRequest hubIn
  class Session hubIn
```

Красный – fan-in ≥ 5, жёлтый – fan-out ≥ 6, фиолетовый – глобальное состояние.

## Граф пакетов

```mermaid
flowchart TD
  analytic["analytic<br/>Ca=1 Ce=1 I=0.5"]
  app["app<br/>Ca=0 Ce=3 I=1.0"]
  data["data<br/>Ca=2 Ce=7 I=0.78"]
  data_outbox["data.outbox<br/>Ca=1 Ce=5 I=0.83"]
  data_sync["data.sync<br/>Ca=1 Ce=6 I=0.86"]
  di["di<br/>Ca=2 Ce=8 I=0.8"]
  domain["domain<br/>Ca=15 Ce=1 I=0.06"]
  domain_model["domain.model<br/>Ca=14 Ce=1 I=0.07"]
  domain_usecase["domain.usecase<br/>Ca=3 Ce=2 I=0.4"]
  feature_auth["feature.auth<br/>Ca=2 Ce=4 I=0.67"]
  feature_catalog["feature.catalog<br/>Ca=2 Ce=5 I=0.71"]
  feature_notifications["feature.notifications<br/>Ca=2 Ce=5 I=0.71"]
  feature_requests["feature.requests<br/>Ca=2 Ce=5 I=0.71"]
  navigation["navigation<br/>Ca=1 Ce=5 I=0.83"]
  network["network<br/>Ca=3 Ce=3 I=0.5"]
  network_dto["network.dto<br/>Ca=3 Ce=0 I=0.0"]
  storage["storage<br/>Ca=3 Ce=2 I=0.4"]
  ui_component["ui.component<br/>Ca=3 Ce=4 I=0.57"]
  ui_text["ui.text<br/>Ca=5 Ce=2 I=0.29"]
  ui_theme["ui.theme<br/>Ca=2 Ce=0 I=0.0"]
  util["util<br/>Ca=2 Ce=0 I=0.0"]
  analytic -->|2| domain
  app -->|2| di
  app -->|1| navigation
  app -->|1| ui_theme
  data -->|1| analytic
  data -->|5| data_outbox
  data -->|3| data_sync
  data -->|10| domain
  data -->|10| domain_model
  data -->|4| network
  data -->|8| storage
  data_outbox -->|3| domain
  data_outbox -->|3| domain_model
  data_outbox -->|1| network
  data_outbox -->|2| network_dto
  data_outbox -->|2| storage
  data_sync -->|1| data
  data_sync -->|9| domain
  data_sync -->|3| domain_model
  data_sync -->|2| network
  data_sync -->|1| network_dto
  data_sync -->|5| storage
  di -->|1| data
  di -->|8| domain
  di -->|2| domain_model
  di -->|2| domain_usecase
  di -->|1| feature_auth
  di -->|2| feature_catalog
  di -->|1| feature_notifications
  di -->|1| feature_requests
  domain -->|10| domain_model
  domain_model -->|2| domain
  domain_usecase -->|8| domain
  domain_usecase -->|3| domain_model
  feature_auth -->|2| domain
  feature_auth -->|1| domain_model
  feature_auth -->|1| domain_usecase
  feature_auth -->|1| ui_text
  feature_catalog -->|8| domain
  feature_catalog -->|5| domain_model
  feature_catalog -->|1| domain_usecase
  feature_catalog -->|2| ui_component
  feature_catalog -->|1| ui_text
  feature_notifications -->|2| domain
  feature_notifications -->|2| domain_model
  feature_notifications -->|1| ui_component
  feature_notifications -->|1| ui_text
  feature_notifications -->|1| util
  feature_requests -->|5| domain
  feature_requests -->|4| domain_model
  feature_requests -->|3| ui_component
  feature_requests -->|2| ui_text
  feature_requests -->|1| util
  navigation -->|3| di
  navigation -->|1| feature_auth
  navigation -->|3| feature_catalog
  navigation -->|2| feature_notifications
  navigation -->|2| feature_requests
  network -->|5| domain
  network -->|4| domain_model
  network -->|5| network_dto
  storage -->|1| domain
  storage -->|10| domain_model
  ui_component -->|1| domain
  ui_component -->|1| domain_model
  ui_component -->|1| ui_text
  ui_component -->|5| ui_theme
  ui_text -->|5| domain
  ui_text -->|1| domain_model
  classDef cyc fill:#fde2e1,stroke:#b42318,color:#000
  class data cyc
  class data_sync cyc
  class domain cyc
  class domain_model cyc
```

Число на стрелке – сколько разных символов пакет-источник берёт из пакета-цели.

## Граф слоёв

Слой модуля: `:feature:*` и `:core:designsystem` – ui, `:core:data` – data, `:core:domain` – domain, `:app` – app.

```mermaid
flowchart TD
  app --> data
  app --> domain
  app --> ui
  data --> domain
  ui --> domain
```

## Поток глобального состояния

Сплошная стрелка – запись или вызов изменяющего метода, пунктир – чтение.

```mermaid
flowchart LR
```

## Метрики файлов

Fan-in – сколько файлов зависят от этого файла напрямую. Fan-out – от скольких файлов зависит он. Затронуто – сколько файлов зависят от него транзитивно.

| Файл | Модуль | Пакет | Строк | Fan-in | Fan-out | I | Затронуто | Доля |
|---|---|---|---|---|---|---|---|---|
| [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | :core:domain | domain.model | 13 | 28 | 0 | 0.0 | 58 | 67% |
| [Errors.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Errors.kt) | :core:domain | domain | 18 | 19 | 0 | 0.0 | 51 | 59% |
| [RequestStatus.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/RequestStatus.kt) | :core:domain | domain | 43 | 12 | 0 | 0.0 | 50 | 57% |
| [DeliveryState.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/DeliveryState.kt) | :core:domain | domain.model | 12 | 9 | 0 | 0.0 | 46 | 53% |
| [CityService.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/CityService.kt) | :core:domain | domain.model | 8 | 8 | 1 | 0.11 | 42 | 49% |
| [Outcome.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Outcome.kt) | :core:domain | domain | 6 | 10 | 0 | 0.0 | 40 | 47% |
| [Session.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Session.kt) | :core:domain | domain.model | 7 | 9 | 1 | 0.1 | 39 | 45% |
| [ServiceRequest.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/ServiceRequest.kt) | :core:domain | domain.model | 21 | 7 | 3 | 0.3 | 38 | 44% |
| [Notification.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Notification.kt) | :core:domain | domain.model | 12 | 4 | 2 | 0.33 | 37 | 43% |
| [CatalogState.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/CatalogState.kt) | :core:domain | domain.model | 8 | 4 | 2 | 0.33 | 36 | 42% |
| [Repositories.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Repositories.kt) | :core:domain | domain | 36 | 14 | 8 | 0.36 | 33 | 38% |
| [AnalyticsEvent.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/AnalyticsEvent.kt) | :core:domain | domain | 35 | 9 | 2 | 0.18 | 26 | 30% |
| [RequestEntity.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/RequestEntity.kt) | :core:data | storage | 25 | 7 | 0 | 0.0 | 21 | 24% |
| [RequestValidator.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/RequestValidator.kt) | :core:domain | domain | 20 | 2 | 1 | 0.33 | 21 | 24% |
| [StatusTexts.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/ui/text/StatusTexts.kt) | :core:designsystem | ui.text | 18 | 3 | 2 | 0.4 | 20 | 23% |
| [RequestDto.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/dto/RequestDto.kt) | :core:data | network.dto | 16 | 5 | 0 | 0.0 | 18 | 21% |
| [AuthDto.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/dto/AuthDto.kt) | :core:data | network.dto | 13 | 3 | 0 | 0.0 | 18 | 21% |
| [ServiceDto.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/dto/ServiceDto.kt) | :core:data | network.dto | 8 | 3 | 0 | 0.0 | 18 | 21% |
| [RequestSync.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/RequestSync.kt) | :core:domain | domain | 13 | 7 | 1 | 0.12 | 17 | 20% |
| [CreateRequestDto.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/dto/CreateRequestDto.kt) | :core:data | network.dto | 9 | 3 | 0 | 0.0 | 16 | 19% |
| [CityApi.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/CityApi.kt) | :core:data | network | 17 | 6 | 4 | 0.4 | 15 | 17% |
| [RequestDao.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/RequestDao.kt) | :core:data | storage | 32 | 5 | 1 | 0.17 | 14 | 16% |
| [Placeholders.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/ui/component/Placeholders.kt) | :core:designsystem | ui.component | 48 | 4 | 0 | 0.0 | 14 | 16% |
| [ErrorTexts.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/ui/text/ErrorTexts.kt) | :core:designsystem | ui.text | 27 | 4 | 2 | 0.33 | 13 | 15% |
| [StatusFilter.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/StatusFilter.kt) | :feature:requests | feature.requests | 22 | 3 | 4 | 0.57 | 13 | 15% |
| [NotificationEntity.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/NotificationEntity.kt) | :core:data | storage | 33 | 4 | 1 | 0.2 | 12 | 14% |
| [ServiceDetailUiState.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/ServiceDetailUiState.kt) | :feature:catalog | feature.catalog | 82 | 3 | 4 | 0.57 | 12 | 14% |
| [RequestsUiState.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/RequestsUiState.kt) | :feature:requests | feature.requests | 71 | 2 | 7 | 0.78 | 12 | 14% |
| [NotificationsUiState.kt](../../../feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/NotificationsUiState.kt) | :feature:notifications | feature.notifications | 39 | 2 | 4 | 0.67 | 12 | 14% |
| [CatalogUiState.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/CatalogUiState.kt) | :feature:catalog | feature.catalog | 46 | 2 | 3 | 0.6 | 12 | 14% |
| [ApiError.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/dto/ApiError.kt) | :core:data | network.dto | 6 | 2 | 0 | 0.0 | 12 | 14% |
| [SubmitRequestUseCase.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/usecase/SubmitRequestUseCase.kt) | :core:domain | domain.usecase | 24 | 2 | 7 | 0.78 | 11 | 13% |
| [OutboxSender.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/outbox/OutboxSender.kt) | :core:data | data.outbox | 76 | 3 | 9 | 0.75 | 10 | 12% |
| [CatalogViewModel.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/CatalogViewModel.kt) | :feature:catalog | feature.catalog | 56 | 2 | 6 | 0.75 | 10 | 12% |
| [ServiceDetailViewModel.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/ServiceDetailViewModel.kt) | :feature:catalog | feature.catalog | 72 | 2 | 6 | 0.75 | 10 | 12% |
| [RequestsViewModel.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/RequestsViewModel.kt) | :feature:requests | feature.requests | 31 | 2 | 4 | 0.67 | 10 | 12% |
| [NotificationsViewModel.kt](../../../feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/NotificationsViewModel.kt) | :feature:notifications | feature.notifications | 26 | 2 | 3 | 0.6 | 10 | 12% |
| [NotificationDao.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/NotificationDao.kt) | :core:data | storage | 19 | 3 | 1 | 0.25 | 9 | 10% |
| [OutboxWorker.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/outbox/OutboxWorker.kt) | :core:data | data.outbox | 21 | 2 | 1 | 0.33 | 9 | 10% |
| [TimeFormat.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/util/TimeFormat.kt) | :core:designsystem | util | 22 | 2 | 0 | 0.0 | 9 | 10% |
| [NetworkMappers.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/NetworkMappers.kt) | :core:data | network | 44 | 3 | 9 | 0.75 | 8 | 9% |
| [DataErrors.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/DataErrors.kt) | :core:data | data | 9 | 3 | 1 | 0.25 | 8 | 9% |
| [UserGraph.kt](../../../app/src/main/kotlin/ru/course/cityservices/di/UserGraph.kt) | :app | di | 88 | 4 | 10 | 0.71 | 7 | 8% |
| [OutboxScheduler.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/outbox/OutboxScheduler.kt) | :core:data | data.outbox | 45 | 3 | 1 | 0.25 | 7 | 8% |
| [StorageMappers.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/StorageMappers.kt) | :core:data | storage | 57 | 2 | 7 | 0.78 | 7 | 8% |
| [AppDatabase.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/AppDatabase.kt) | :core:data | storage | 27 | 2 | 4 | 0.67 | 7 | 8% |
| [LoginUiState.kt](../../../feature/auth/src/main/kotlin/ru/course/cityservices/feature/auth/LoginUiState.kt) | :feature:auth | feature.auth | 57 | 2 | 3 | 0.6 | 7 | 8% |
| [RequestUpdatesSource.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/sync/RequestUpdatesSource.kt) | :core:data | data.sync | 18 | 2 | 2 | 0.5 | 7 | 8% |
| [Theme.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/ui/theme/Theme.kt) | :core:designsystem | ui.theme | 24 | 2 | 0 | 0.0 | 7 | 8% |
| [LoginUseCase.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/usecase/LoginUseCase.kt) | :core:domain | domain.usecase | 14 | 2 | 4 | 0.67 | 6 | 7% |
| [PollingPolicy.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/sync/PollingPolicy.kt) | :core:data | data.sync | 41 | 2 | 3 | 0.6 | 6 | 7% |
| [SessionStore.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/SessionStore.kt) | :core:data | storage | 54 | 2 | 2 | 0.5 | 6 | 7% |
| [TransactionRunner.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/storage/TransactionRunner.kt) | :core:data | storage | 13 | 2 | 1 | 0.33 | 6 | 7% |
| [StatusBadge.kt](../../../core/designsystem/src/main/kotlin/ru/course/cityservices/ui/component/StatusBadge.kt) | :core:designsystem | ui.component | 63 | 1 | 4 | 0.8 | 6 | 7% |
| [ServiceCard.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/ServiceCard.kt) | :feature:catalog | feature.catalog | 43 | 1 | 1 | 0.5 | 6 | 7% |
| [SessionState.kt](../../../app/src/main/kotlin/ru/course/cityservices/di/SessionState.kt) | :app | di | 8 | 3 | 1 | 0.25 | 5 | 6% |
| [LoginViewModel.kt](../../../feature/auth/src/main/kotlin/ru/course/cityservices/feature/auth/LoginViewModel.kt) | :feature:auth | feature.auth | 33 | 2 | 2 | 0.5 | 5 | 6% |
| [RequestSyncImpl.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/sync/RequestSyncImpl.kt) | :core:data | data.sync | 151 | 1 | 14 | 0.93 | 5 | 6% |
| [CatalogRepositoryImpl.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/CatalogRepositoryImpl.kt) | :core:data | data | 34 | 1 | 9 | 0.9 | 5 | 6% |
| [SessionRepositoryImpl.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/SessionRepositoryImpl.kt) | :core:data | data | 38 | 1 | 9 | 0.9 | 5 | 6% |
| [PollingUpdatesSource.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/sync/PollingUpdatesSource.kt) | :core:data | data.sync | 98 | 1 | 7 | 0.88 | 5 | 6% |
| [RequestsScreen.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/RequestsScreen.kt) | :feature:requests | feature.requests | 168 | 1 | 7 | 0.88 | 5 | 6% |
| [RoomRequestRepository.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/RoomRequestRepository.kt) | :core:data | data | 36 | 1 | 6 | 0.86 | 5 | 6% |
| [FakeApi.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/network/FakeApi.kt) | :core:data | network | 251 | 1 | 6 | 0.86 | 5 | 6% |
| [CatalogScreen.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/CatalogScreen.kt) | :feature:catalog | feature.catalog | 116 | 1 | 6 | 0.86 | 5 | 6% |
| [RoomNotificationRepository.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/RoomNotificationRepository.kt) | :core:data | data | 23 | 1 | 5 | 0.83 | 5 | 6% |
| [ServiceDetailScreen.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/ServiceDetailScreen.kt) | :feature:catalog | feature.catalog | 144 | 1 | 4 | 0.8 | 5 | 6% |
| [NotificationsScreen.kt](../../../feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/NotificationsScreen.kt) | :feature:notifications | feature.notifications | 88 | 1 | 4 | 0.8 | 5 | 6% |
| [OutboxReconciler.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/outbox/OutboxReconciler.kt) | :core:data | data.outbox | 18 | 1 | 3 | 0.75 | 5 | 6% |
| [CityWorkerFactory.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/outbox/CityWorkerFactory.kt) | :core:data | data.outbox | 23 | 1 | 2 | 0.67 | 5 | 6% |
| [LogcatAnalytics.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/analytic/LogcatAnalytics.kt) | :core:data | analytic | 13 | 1 | 1 | 0.5 | 5 | 6% |
| [DataGraph.kt](../../../core/data/src/main/kotlin/ru/course/cityservices/data/DataGraph.kt) | :core:data | data | 94 | 1 | 21 | 0.95 | 4 | 5% |
| [SessionManager.kt](../../../app/src/main/kotlin/ru/course/cityservices/di/SessionManager.kt) | :app | di | 41 | 1 | 4 | 0.8 | 4 | 5% |
| [CatalogRoute.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/CatalogRoute.kt) | :feature:catalog | feature.catalog | 29 | 1 | 3 | 0.75 | 4 | 5% |
| [ServiceDetailRoute.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/ServiceDetailRoute.kt) | :feature:catalog | feature.catalog | 32 | 1 | 3 | 0.75 | 4 | 5% |
| [RequestsRoute.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/RequestsRoute.kt) | :feature:requests | feature.requests | 18 | 1 | 2 | 0.67 | 4 | 5% |
| [NotificationsRoute.kt](../../../feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/NotificationsRoute.kt) | :feature:notifications | feature.notifications | 17 | 1 | 2 | 0.67 | 4 | 5% |
| [AppGraph.kt](../../../app/src/main/kotlin/ru/course/cityservices/di/AppGraph.kt) | :app | di | 48 | 3 | 6 | 0.67 | 3 | 3% |
| [CatalogNavigation.kt](../../../feature/catalog/src/main/kotlin/ru/course/cityservices/feature/catalog/CatalogNavigation.kt) | :feature:catalog | feature.catalog | 48 | 1 | 3 | 0.75 | 3 | 3% |
| [LoginScreen.kt](../../../feature/auth/src/main/kotlin/ru/course/cityservices/feature/auth/LoginScreen.kt) | :feature:auth | feature.auth | 111 | 1 | 2 | 0.67 | 3 | 3% |
| [RequestsNavigation.kt](../../../feature/requests/src/main/kotlin/ru/course/cityservices/feature/requests/RequestsNavigation.kt) | :feature:requests | feature.requests | 21 | 1 | 1 | 0.5 | 3 | 3% |
| [NotificationsNavigation.kt](../../../feature/notifications/src/main/kotlin/ru/course/cityservices/feature/notifications/NotificationsNavigation.kt) | :feature:notifications | feature.notifications | 21 | 1 | 1 | 0.5 | 3 | 3% |
| [SessionNavHost.kt](../../../app/src/main/kotlin/ru/course/cityservices/navigation/SessionNavHost.kt) | :app | navigation | 44 | 1 | 4 | 0.8 | 2 | 2% |
| [LoginRoute.kt](../../../feature/auth/src/main/kotlin/ru/course/cityservices/feature/auth/LoginRoute.kt) | :feature:auth | feature.auth | 16 | 1 | 2 | 0.67 | 2 | 2% |
| [CityServicesRoot.kt](../../../app/src/main/kotlin/ru/course/cityservices/navigation/CityServicesRoot.kt) | :app | navigation | 52 | 1 | 4 | 0.8 | 1 | 1% |
| [CityServicesApplication.kt](../../../app/src/main/kotlin/ru/course/cityservices/CityServicesApplication.kt) | :app | app | 23 | 1 | 1 | 0.5 | 1 | 1% |
| [MainActivity.kt](../../../app/src/main/kotlin/ru/course/cityservices/MainActivity.kt) | :app | app | 30 | 0 | 5 | 1.0 | 0 | 0% |

## Метрики пакетов

Ca – входящие пакеты, Ce – исходящие, I = Ce/(Ca+Ce), A – доля абстрактных типов, D = |A+I−1| – расстояние от главной последовательности.

| Пакет | Модуль | Слой | Файлов | Типов | Ca | Ce | I | A | D | Фреймворки |
|---|---|---|---|---|---|---|---|---|---|---|
| analytic | :core:data | data | 1 | 1 | 1 | 1 | 0.5 | 0.0 | 0.5 | Android SDK (LogcatAnalytics) |
| app | :app | app | 2 | 2 | 0 | 3 | 1.0 | 0.0 | 0.0 | Activity (MainActivity); Android SDK (CityServicesApplication, MainActivity); WorkManager (CityServicesApplication) |
| data | :core:data | data | 6 | 5 | 2 | 7 | 0.78 | 0.0 | 0.22 | Android SDK (DataGraph); Coroutines (CatalogRepositoryImpl, DataGraph, RoomNotificationRepository, RoomRequestRepository, SessionRepositoryImpl); Lifecycle/ViewModel (DataGraph); WorkManager (DataGraph) |
| data.outbox | :core:data | data | 5 | 7 | 1 | 5 | 0.83 | 0.14 | 0.02 | Android SDK (CityWorkerFactory, OutboxScheduler, OutboxWorker); Coroutines (OutboxSender); WorkManager (CityWorkerFactory, OutboxScheduler, OutboxWorker) |
| data.sync | :core:data | data | 4 | 4 | 1 | 6 | 0.86 | 0.25 | 0.11 | Coroutines (PollingUpdatesSource, RequestSyncImpl, RequestUpdatesSource) |
| di | :app | app | 4 | 4 | 2 | 8 | 0.8 | 0.25 | 0.05 | Android SDK (AppGraph); Coroutines (AppGraph, SessionManager, UserGraph); Lifecycle/ViewModel (AppGraph, UserGraph) |
| domain | :core:domain | domain | 7 | 17 | 15 | 1 | 0.06 | 0.65 | 0.29 | Coroutines (Repositories, RequestSync) |
| domain.model | :core:domain | domain | 7 | 12 | 14 | 1 | 0.07 | 0.08 | 0.85 | – |
| domain.usecase | :core:domain | domain | 2 | 2 | 3 | 2 | 0.4 | 0.0 | 0.6 | – |
| feature.auth | :feature:auth | ui | 4 | 3 | 2 | 4 | 0.67 | 0.67 | 0.33 | Compose Runtime (LoginRoute, LoginScreen); Compose UI (LoginScreen); Coroutines (LoginViewModel); Lifecycle/ViewModel (LoginRoute, LoginViewModel) |
| feature.catalog | :feature:catalog | ui | 10 | 7 | 2 | 5 | 0.71 | 0.43 | 0.14 | Compose Runtime (CatalogRoute, CatalogScreen, ServiceCard, ServiceDetailRoute, ServiceDetailScreen); Compose UI (CatalogScreen, ServiceCard, ServiceDetailScreen); Coroutines (CatalogViewModel, ServiceDetailViewModel); Lifecycle/ViewModel (CatalogNavigation, CatalogRoute, CatalogViewModel, ServiceDetailRoute, ServiceDetailViewModel); Navigation (CatalogNavigation) |
| feature.notifications | :feature:notifications | ui | 5 | 4 | 2 | 5 | 0.71 | 0.25 | 0.04 | Compose Runtime (NotificationsRoute, NotificationsScreen); Compose UI (NotificationsScreen); Coroutines (NotificationsViewModel); Lifecycle/ViewModel (NotificationsNavigation, NotificationsRoute, NotificationsViewModel); Navigation (NotificationsNavigation) |
| feature.requests | :feature:requests | ui | 6 | 5 | 2 | 5 | 0.71 | 0.2 | 0.09 | Compose Runtime (RequestsRoute, RequestsScreen); Compose UI (RequestsScreen); Coroutines (RequestsViewModel); Lifecycle/ViewModel (RequestsNavigation, RequestsRoute, RequestsViewModel); Navigation (RequestsNavigation) |
| navigation | :app | app | 2 | 0 | 1 | 5 | 0.83 | 0.0 | 0.17 | Compose Runtime (CityServicesRoot, SessionNavHost); Compose UI (CityServicesRoot); Lifecycle/ViewModel (CityServicesRoot); Navigation (SessionNavHost) |
| network | :core:data | data | 3 | 2 | 3 | 3 | 0.5 | 0.5 | 0.0 | Coroutines (FakeApi) |
| network.dto | :core:data | data | 5 | 5 | 3 | 0 | 0.0 | 0.2 | 0.8 | – |
| storage | :core:data | data | 8 | 9 | 3 | 2 | 0.4 | 0.56 | 0.04 | Android SDK (AppDatabase, SessionStore); Coroutines (NotificationDao, RequestDao, SessionStore); DataStore (SessionStore); Room (AppDatabase, NotificationDao, NotificationEntity, RequestDao, RequestEntity, TransactionRunner) |
| ui.component | :core:designsystem | ui | 2 | 0 | 3 | 4 | 0.57 | 0.0 | 0.43 | Compose Runtime (Placeholders, StatusBadge); Compose UI (Placeholders, StatusBadge) |
| ui.text | :core:designsystem | ui | 2 | 2 | 5 | 2 | 0.29 | 0.0 | 0.71 | – |
| ui.theme | :core:designsystem | ui | 1 | 0 | 2 | 0 | 0.0 | 0.0 | 1.0 | Compose Runtime (Theme); Compose UI (Theme) |
| util | :core:designsystem | ui | 1 | 1 | 2 | 0 | 0.0 | 0.0 | 1.0 | – |

## Циклы

- Модули: нет
- Файлы: нет
- Пакеты: domain ↔ domain.model; data ↔ data.sync
- Слои: нет

Правило R9 проверяет циклы модулей. Цикл пакетов внутри одного модуля не нарушает границ модулей и приведён для сведения.

## Символы с наибольшим влиянием

| Символ | Вид | Файл | Прямых файлов | Модулей | Транзитивно | Пользователи |
|---|---|---|---|---|---|---|
| `RequestStatus` | class | [RequestStatus.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/RequestStatus.kt) | 12 | 5 | 50 | PollingPolicy, RequestSyncImpl, NetworkMappers, StorageMappers, StatusBadge, StatusTexts, AnalyticsEvent, Notification, ServiceRequest, NotificationsUiState, RequestsUiState, StatusFilter |
| `ServiceId` | class | [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | 12 | 4 | 50 | UserGraph, CatalogRepositoryImpl, NetworkMappers, StorageMappers, AnalyticsEvent, Repositories, CityService, ServiceRequest, CatalogNavigation, CatalogRoute, CatalogViewModel, ServiceDetailViewModel |
| `DataError` | interface | [Errors.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Errors.kt) | 13 | 5 | 49 | CatalogRepositoryImpl, DataErrors, NetworkMappers, ErrorTexts, Repositories, RequestSync, CatalogState, CatalogScreen, CatalogUiState, CatalogViewModel, ServiceDetailUiState, RequestsScreen, RequestsUiState |
| `RequestId` | class | [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | 11 | 4 | 48 | RoomRequestRepository, OutboxSender, RequestSyncImpl, StorageMappers, AnalyticsEvent, Repositories, Notification, ServiceRequest, SubmitRequestUseCase, ServiceDetailUiState, RequestsUiState |
| `DeliveryState` | class | [DeliveryState.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/DeliveryState.kt) | 9 | 4 | 46 | OutboxSender, PollingPolicy, RequestSyncImpl, StorageMappers, StatusBadge, StatusTexts, ServiceRequest, RequestsUiState, StatusFilter |
| `UserId` | class | [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | 11 | 2 | 44 | DataGraph, RoomNotificationRepository, RoomRequestRepository, OutboxReconciler, PollingUpdatesSource, RequestSyncImpl, NetworkMappers, SessionStore, StorageMappers, AnalyticsEvent, Session |
| `CityService` | class | [CityService.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/CityService.kt) | 8 | 3 | 42 | CatalogRepositoryImpl, NetworkMappers, Repositories, CatalogState, CatalogScreen, CatalogUiState, ServiceCard, ServiceDetailUiState |
| `LoginError` | interface | [Errors.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Errors.kt) | 6 | 4 | 42 | SessionRepositoryImpl, NetworkMappers, ErrorTexts, Repositories, LoginUseCase, LoginUiState |
| `Outcome` | interface | [Outcome.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/Outcome.kt) | 10 | 4 | 40 | CatalogRepositoryImpl, SessionRepositoryImpl, RequestSyncImpl, NetworkMappers, Repositories, LoginUseCase, SubmitRequestUseCase, LoginUiState, CatalogViewModel, ServiceDetailUiState |
| `Session` | class | [Session.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Session.kt) | 9 | 4 | 39 | AppGraph, SessionManager, UserGraph, SessionRepositoryImpl, NetworkMappers, SessionStore, Repositories, LoginUseCase, LoginUiState |
| `ServerRequestId` | class | [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | 3 | 3 | 39 | StorageMappers, ServiceRequest, RequestsUiState |
| `NotificationId` | class | [Ids.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Ids.kt) | 7 | 3 | 38 | RoomNotificationRepository, StorageMappers, Repositories, Notification, NotificationsScreen, NotificationsUiState, NotificationsViewModel |
| `ServiceRequest` | class | [ServiceRequest.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/ServiceRequest.kt) | 5 | 3 | 38 | RoomRequestRepository, StorageMappers, Repositories, RequestsUiState, StatusFilter |
| `Notification` | class | [Notification.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/Notification.kt) | 4 | 3 | 37 | RoomNotificationRepository, StorageMappers, Repositories, NotificationsUiState |
| `CatalogState` | interface | [CatalogState.kt](../../../core/domain/src/main/kotlin/ru/course/cityservices/domain/model/CatalogState.kt) | 4 | 3 | 36 | CatalogRepositoryImpl, Repositories, CatalogUiState, ServiceDetailViewModel |

## Распространение моделей данных

Ячейка – файлы модуля, которые используют модель.

| Модель | Объявлена в | `:app` | `:core:data` | `:core:designsystem` | `:core:domain` | `:feature:auth` | `:feature:catalog` | `:feature:notifications` | `:feature:requests` | Модулей |
|---|---|---|---|---|---|---|---|---|---|---|
| `ErrorSource` | :core:domain | UserGraph | RequestSyncImpl |  |  |  |  |  |  | 2 |
| `ValidationError` | :core:domain |  |  | ErrorTexts | RequestValidator, SubmitRequestUseCase |  | ServiceDetailScreen, ServiceDetailUiState |  |  | 3 |
| `RequestStatus` | :core:domain |  | NetworkMappers, PollingPolicy, RequestSyncImpl, StorageMappers | StatusBadge, StatusTexts | AnalyticsEvent, Notification, ServiceRequest |  |  | NotificationsUiState | RequestsUiState, StatusFilter | 5 |
| `StatusTransition` | :core:domain |  | RequestSyncImpl |  |  |  |  |  |  | 1 |
| `CityService` | :core:domain |  | CatalogRepositoryImpl, NetworkMappers |  | CatalogState, Repositories |  | CatalogScreen, CatalogUiState, ServiceCard, ServiceDetailUiState |  |  | 3 |
| `DeliveryState` | :core:domain |  | OutboxSender, PollingPolicy, RequestSyncImpl, StorageMappers | StatusBadge, StatusTexts | ServiceRequest |  |  |  | RequestsUiState, StatusFilter | 4 |
| `Notification` | :core:domain |  | RoomNotificationRepository, StorageMappers |  | Repositories |  |  | NotificationsUiState |  | 3 |
| `ServiceRequest` | :core:domain |  | RoomRequestRepository, StorageMappers |  | Repositories |  |  |  | RequestsUiState, StatusFilter | 3 |
| `RequestDraft` | :core:domain |  | RoomRequestRepository, StorageMappers |  | Repositories, SubmitRequestUseCase |  | ServiceDetailViewModel |  |  | 3 |
| `Session` | :core:domain | AppGraph, SessionManager, UserGraph | NetworkMappers, SessionRepositoryImpl, SessionStore |  | LoginUseCase, Repositories | LoginUiState |  |  |  | 4 |
| `OutboxResult` | :core:data |  | OutboxWorker |  |  |  |  |  |  | 1 |
| `AuthDto` | :core:data |  | CityApi, FakeApi, NetworkMappers |  |  |  |  |  |  | 1 |
| `CreateRequestDto` | :core:data |  | CityApi, FakeApi, OutboxSender |  |  |  |  |  |  | 1 |
| `RequestDto` | :core:data |  | CityApi, FakeApi, PollingUpdatesSource, RequestSyncImpl, RequestUpdatesSource |  |  |  |  |  |  | 1 |
| `ServiceDto` | :core:data |  | CityApi, FakeApi, NetworkMappers |  |  |  |  |  |  | 1 |
| `NotificationEntity` | :core:data |  | AppDatabase, NotificationDao, RequestSyncImpl, StorageMappers |  |  |  |  |  |  | 1 |
| `RequestEntity` | :core:data |  | AppDatabase, NotificationEntity, OutboxSender, PollingPolicy, RequestDao, RequestSyncImpl, StorageMappers |  |  |  |  |  |  | 1 |
| `ServiceDetail` | :feature:catalog | SessionNavHost |  |  |  |  |  |  |  | 1 |
| `RequestItem` | :feature:requests |  |  |  |  |  |  |  | RequestsScreen | 1 |
| `StatusFilter` | :feature:requests |  |  |  |  |  |  |  | RequestsScreen, RequestsUiState, RequestsViewModel | 1 |
| `NotificationItem` | :feature:notifications |  |  |  |  |  |  | NotificationsScreen |  | 1 |

## Обращения к глобальному состоянию

Нет.

## Зависимости UI от инфраструктуры

UI-файлы (`:feature:*`, `:core:designsystem`), которые берут символы из `:app` или `:core:data`.

Нет.

## Кандидаты в неиспользуемый код

Эвристика: имя больше нигде не встречается в main. Проверьте вручную.

| Символ | Вид | Где | Используется в тестах |
|---|---|---|---|

## Архитектурные правила

| Правило | Описание | Нарушений |
|---|---|---|
| R1 | UI не зависит от :app (графы, сервис-локатор) | 0 |
| R2 | UI не читает и не пишет глобальное состояние | 0 |
| R3 | UI не зависит от слоя данных :core:data | 0 |
| R4 | Экраны не вызывают аналитику напрямую (только ViewModel) | 0 |
| R5 | Доменные модели не зависят от фреймворков хранения (входит в R6) | 0 |
| R6 | :core:domain не зависит от Android и других модулей | 0 |
| R7 | Сеть не отдаёт Room-сущности наружу | 0 |
| R8 | :core:data не зависит от Compose (для :core:domain – R6) | 0 |
| R9 | Нет циклов между модулями | 0 |
| R10 | Нет глобального изменяемого состояния | 0 |
| R16 | Модули экранов не зависят друг от друга | 0 |

Нарушений нет.

## Тесты → main

| Тест | Зависит от | Символы |
|---|---|---|
| Fakes | UserGraph | UserGraph |
| Fakes | AnalyticsEvent | Analytics, AnalyticsEvent |
| Fakes | Errors | DataError, LoginError |
| Fakes | Outcome | Outcome |
| Fakes | Repositories | CatalogRepository, NotificationRepository, RequestRepository, SessionRepository |
| Fakes | RequestSync | RequestSync, SyncStatus |
| Fakes | CatalogState | CatalogState |
| Fakes | CityService | CityService |
| Fakes | Ids | NotificationId, RequestId, ServiceId, UserId |
| Fakes | Notification | Notification |
| Fakes | ServiceRequest | RequestDraft, ServiceRequest |
| Fakes | Session | Session |
| SessionManagerTest | SessionManager | SessionManager |
| SessionManagerTest | SessionState | SessionState |
| SessionManagerTest | UserGraph | UserGraph |
| SessionManagerTest | CatalogViewModel | CatalogViewModel |
| UserGraphFactoriesTest | UserGraph | UserGraph |
| UserGraphFactoriesTest | CatalogState | CatalogState |
| UserGraphFactoriesTest | Ids | NotificationId, ServiceId |
| UserGraphFactoriesTest | CatalogUiState | CatalogUiState |
| UserGraphFactoriesTest | CatalogViewModel | CatalogViewModel |
| UserGraphFactoriesTest | ServiceDetailViewModel | ServiceDetailViewModel |
| UserGraphFactoriesTest | NotificationsViewModel | NotificationsViewModel |
| UserGraphFactoriesTest | RequestsViewModel | RequestsViewModel |
| UserGraphTest | AnalyticsEvent | AnalyticsEvent, ErrorSource |
| UserGraphTest | Outcome | Outcome |
| UserGraphTest | Ids | RequestId, ServiceId |
| UserGraphTest | ServiceRequest | RequestDraft |
| CatalogRepositoryImplTest | CatalogRepositoryImpl | CatalogRepositoryImpl |
| CatalogRepositoryImplTest | ServiceDto | ServiceDto |
| CatalogRepositoryImplTest | Errors | DataError |
| CatalogRepositoryImplTest | Outcome | Outcome |
| CatalogRepositoryImplTest | CatalogState | CatalogState |
| CatalogRepositoryImplTest | CityService | CityService |
| CatalogRepositoryImplTest | Ids | ServiceId |
| Fakes | CityApi | CityApi |
| Fakes | AuthDto | AuthDto |
| Fakes | CreateRequestDto | CreateRequestDto |
| Fakes | RequestDto | RequestDto |
| Fakes | ServiceDto | ServiceDto |
| Fakes | NotificationDao | NotificationDao |
| Fakes | NotificationEntity | NotificationEntity |
| Fakes | RequestDao | RequestDao |
| Fakes | RequestEntity | RequestEntity |
| Fakes | SessionStore | SessionStorage |
| Fakes | TransactionRunner | TransactionRunner |
| Fakes | AnalyticsEvent | Analytics, AnalyticsEvent |
| Fakes | Session | Session |
| RoomNotificationRepositoryTest | RoomNotificationRepository | RoomNotificationRepository |
| RoomNotificationRepositoryTest | NotificationEntity | NotificationEntity |
| RoomNotificationRepositoryTest | Ids | NotificationId, UserId |
| RoomRequestRepositoryTest | RoomRequestRepository | RoomRequestRepository |
| RoomRequestRepositoryTest | RequestEntity | RequestEntity |
| RoomRequestRepositoryTest | RequestStatus | RequestStatus |
| RoomRequestRepositoryTest | DeliveryState | DeliveryState |
| RoomRequestRepositoryTest | Ids | RequestId, ServiceId, UserId |
| RoomRequestRepositoryTest | ServiceRequest | RequestDraft |
| SessionRepositoryImplTest | SessionRepositoryImpl | SessionRepositoryImpl |
| SessionRepositoryImplTest | AuthDto | AuthDto |
| SessionRepositoryImplTest | AnalyticsEvent | AnalyticsEvent |
| SessionRepositoryImplTest | Errors | DataError, LoginError |
| SessionRepositoryImplTest | Outcome | Outcome |
| SessionRepositoryImplTest | Ids | UserId |
| SessionRepositoryImplTest | Session | Session |
| OutboxReconcilerTest | OutboxReconciler | OutboxReconciler |
| OutboxReconcilerTest | RequestEntity | RequestEntity |
| OutboxReconcilerTest | Ids | UserId |
| OutboxSenderTest | SessionRepositoryImpl | SessionRepositoryImpl |
| OutboxSenderTest | OutboxSender | OutboxResult, OutboxSender |
| OutboxSenderTest | CityApi | CityApi |
| OutboxSenderTest | FakeApi | FakeApi |
| OutboxSenderTest | ApiError | ApiError |
| OutboxSenderTest | CreateRequestDto | CreateRequestDto |
| OutboxSenderTest | RequestDto | RequestDto |
| OutboxSenderTest | RequestEntity | RequestEntity |
| OutboxSenderTest | AnalyticsEvent | AnalyticsEvent |
| OutboxSenderTest | Ids | RequestId, UserId |
| OutboxSenderTest | Session | Session |
| OutboxWorkRequestTest | OutboxScheduler | WorkManagerOutboxScheduler, outboxWorkRequest |
| OutboxWorkRequestTest | OutboxSender | OutboxResult |
| OutboxWorkRequestTest | OutboxWorker | OutboxWorker, toWorkerResult |
| OutboxWorkerTest | SessionRepositoryImpl | SessionRepositoryImpl |
| OutboxWorkerTest | CityWorkerFactory | CityWorkerFactory |
| OutboxWorkerTest | OutboxSender | OutboxSender |
| OutboxWorkerTest | OutboxWorker | OutboxWorker |
| OutboxWorkerTest | RequestEntity | RequestEntity |
| OutboxWorkerTest | Ids | UserId |
| OutboxWorkerTest | Session | Session |
| PollingPolicyTest | PollingPolicy | PollingPolicy, isAwaitingStatus |
| PollingPolicyTest | RequestEntity | RequestEntity |
| PollingUpdatesSourceTest | PollingUpdatesSource | PollingUpdatesSource |
| PollingUpdatesSourceTest | RequestDto | RequestDto |
| PollingUpdatesSourceTest | Errors | DataError |
| PollingUpdatesSourceTest | RequestSync | SyncStatus |
| PollingUpdatesSourceTest | Ids | UserId |
| RequestSyncImplTest | RequestSyncImpl | RequestSyncImpl |
| RequestSyncImplTest | RequestUpdatesSource | RequestUpdatesSource |
| RequestSyncImplTest | FakeApi | FakeApi |
| RequestSyncImplTest | RequestDto | RequestDto |
| RequestSyncImplTest | NotificationEntity | NotificationEntity |
| RequestSyncImplTest | RequestEntity | RequestEntity |
| RequestSyncImplTest | AnalyticsEvent | AnalyticsEvent, ErrorSource |
| RequestSyncImplTest | RequestStatus | RequestStatus |
| RequestSyncImplTest | RequestSync | SyncStatus |
| RequestSyncImplTest | Ids | RequestId, UserId |
| FakeApiTest | FakeApi | FakeApi |
| FakeApiTest | ApiError | ApiError |
| FakeApiTest | AuthDto | AuthDto |
| FakeApiTest | CreateRequestDto | CreateRequestDto |
| NetworkMappersTest | NetworkMappers | parseRequestStatus, toDomain, toSession |
| NetworkMappersTest | AuthDto | AuthDto |
| NetworkMappersTest | ServiceDto | ServiceDto |
| NetworkMappersTest | AnalyticsEvent | AnalyticsEvent |
| NetworkMappersTest | Errors | DataError, LoginError |
| NetworkMappersTest | Outcome | Outcome |
| NetworkMappersTest | RequestStatus | RequestStatus |
| NetworkMappersTest | CityService | CityService |
| NetworkMappersTest | Ids | ServiceId, UserId |
| NetworkMappersTest | Session | Session |
| RoomDaoTest | AppDatabase | AppDatabase |
| RoomDaoTest | NotificationEntity | NotificationEntity |
| RoomDaoTest | RequestEntity | RequestEntity |
| RoomDaoTest | TransactionRunner | RoomTransactionRunner |
| StorageMappersTest | NotificationEntity | NotificationEntity |
| StorageMappersTest | RequestEntity | RequestEntity |
| StorageMappersTest | StorageMappers | toDomainOrNull, toPendingEntity |
| StorageMappersTest | RequestStatus | RequestStatus |
| StorageMappersTest | DeliveryState | DeliveryState |
| StorageMappersTest | Ids | NotificationId, RequestId, ServerRequestId, ServiceId, UserId |
| StorageMappersTest | Notification | Notification |
| StorageMappersTest | ServiceRequest | RequestDraft, ServiceRequest |
| ErrorTextsTest | ErrorTexts | ErrorTexts |
| ErrorTextsTest | StatusTexts | StatusTexts |
| ErrorTextsTest | Errors | DataError, LoginError, ValidationError |
| ErrorTextsTest | RequestStatus | RequestStatus |
| ErrorTextsTest | DeliveryState | DeliveryState |
| TimeFormatTest | TimeFormat | TimeFormat |
| Fakes | AnalyticsEvent | Analytics, AnalyticsEvent |
| Fakes | Errors | LoginError |
| Fakes | Outcome | Outcome |
| Fakes | Repositories | RequestRepository, SessionRepository |
| Fakes | Ids | RequestId |
| Fakes | ServiceRequest | RequestDraft, ServiceRequest |
| Fakes | Session | Session |
| RequestValidatorTest | Errors | ValidationError |
| RequestValidatorTest | RequestValidator | RequestValidator |
| StatusRulesTest | RequestStatus | RequestStatus, StatusRules, StatusTransition |
| LoginUseCaseTest | Errors | LoginError |
| LoginUseCaseTest | Outcome | Outcome |
| LoginUseCaseTest | Ids | UserId |
| LoginUseCaseTest | Session | Session |
| LoginUseCaseTest | LoginUseCase | LoginUseCase |
| SubmitRequestUseCaseTest | AnalyticsEvent | AnalyticsEvent |
| SubmitRequestUseCaseTest | Errors | ValidationError |
| SubmitRequestUseCaseTest | Outcome | Outcome |
| SubmitRequestUseCaseTest | Ids | RequestId, ServiceId |
| SubmitRequestUseCaseTest | ServiceRequest | RequestDraft |
| SubmitRequestUseCaseTest | SubmitRequestUseCase | SubmitRequestUseCase |
| LoginViewModelTest | Errors | DataError, LoginError |
| LoginViewModelTest | Outcome | Outcome |
| LoginViewModelTest | Repositories | SessionRepository |
| LoginViewModelTest | Ids | UserId |
| LoginViewModelTest | Session | Session |
| LoginViewModelTest | LoginUseCase | LoginUseCase |
| LoginViewModelTest | LoginUiState | DEMO_PASSWORD, DEMO_USERNAME, LoginEvent, LoginUiState, canSubmit, reduceLogin |
| LoginViewModelTest | LoginViewModel | LoginViewModel |
| CatalogRoutesTest | CatalogNavigation | Catalog, ServiceDetail |
| CatalogViewModelTest | AnalyticsEvent | AnalyticsEvent |
| CatalogViewModelTest | Errors | DataError |
| CatalogViewModelTest | Outcome | Outcome |
| CatalogViewModelTest | CatalogState | CatalogState |
| CatalogViewModelTest | CatalogUiState | CatalogUiState, catalogUiState |
| CatalogViewModelTest | CatalogViewModel | CatalogViewModel |
| Fakes | AnalyticsEvent | Analytics, AnalyticsEvent |
| Fakes | Errors | DataError, LoginError |
| Fakes | Outcome | Outcome |
| Fakes | Repositories | CatalogRepository, NotificationRepository, RequestRepository, SessionRepository |
| Fakes | CatalogState | CatalogState |
| Fakes | CityService | CityService |
| Fakes | Ids | NotificationId, RequestId, ServiceId, UserId |
| Fakes | Notification | Notification |
| Fakes | ServiceRequest | RequestDraft, ServiceRequest |
| Fakes | Session | Session |
| ServiceDetailViewModelTest | AnalyticsEvent | AnalyticsEvent |
| ServiceDetailViewModelTest | Errors | DataError, ValidationError |
| ServiceDetailViewModelTest | Outcome | Outcome |
| ServiceDetailViewModelTest | CatalogState | CatalogState |
| ServiceDetailViewModelTest | Ids | RequestId, ServiceId |
| ServiceDetailViewModelTest | ServiceRequest | RequestDraft |
| ServiceDetailViewModelTest | SubmitRequestUseCase | SubmitRequestUseCase |
| ServiceDetailViewModelTest | ServiceDetailUiState | ServiceDetailEvent, ServiceDetailUiState, addressErrors, commentErrors, reduceServiceDetail |
| ServiceDetailViewModelTest | ServiceDetailViewModel | ServiceDetailViewModel |
| Fakes | Repositories | NotificationRepository |
| Fakes | RequestStatus | RequestStatus |
| Fakes | Ids | NotificationId, RequestId |
| Fakes | Notification | Notification |
| NotificationsViewModelTest | RequestStatus | RequestStatus |
| NotificationsViewModelTest | Ids | NotificationId |
| NotificationsViewModelTest | NotificationsUiState | NotificationsUiState, notificationsUiState, text |
| NotificationsViewModelTest | NotificationsViewModel | NotificationsViewModel |
| Fakes | Repositories | RequestRepository |
| Fakes | RequestStatus | RequestStatus |
| Fakes | RequestSync | RequestSync, SyncStatus |
| Fakes | DeliveryState | DeliveryState |
| Fakes | Ids | RequestId, ServerRequestId, ServiceId |
| Fakes | ServiceRequest | RequestDraft, ServiceRequest |
| RequestsViewModelTest | Errors | DataError |
| RequestsViewModelTest | RequestStatus | RequestStatus |
| RequestsViewModelTest | RequestSync | SyncStatus |
| RequestsViewModelTest | DeliveryState | DeliveryState |
| RequestsViewModelTest | Ids | RequestId |
| RequestsViewModelTest | RequestsUiState | RequestsUiState, allFilters, requestsUiState |
| RequestsViewModelTest | RequestsViewModel | RequestsViewModel |
| RequestsViewModelTest | StatusFilter | StatusFilter |
