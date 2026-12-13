# Этап 3. Проектирование архитектуры «Городских услуг»

Документ описывает новую архитектуру приложения: из каких частей она состоит, за что отвечает каждая часть, как части связаны, какие у них интерфейсы и модели данных. Схема построена по решениям ADR-001…008 ([docs/adr](../adr/README.md)) и закрывает проблемы, найденные на этапе 1 ([отчёт](../analysis/report.md)).

На этапе 4 код нужно привести именно к этой схеме. Если при реализации что-то придётся изменить, сначала меняется этот документ, затем код.

## Содержание

1. [Допущения](#1-допущения)
2. [Общая схема](#2-общая-схема)
3. [Модули и их границы](#3-модули-и-их-границы)
4. [Области жизни объектов](#4-области-жизни-объектов)
5. [Компоненты и их обязанности](#5-компоненты-и-их-обязанности)
6. [Интерфейсы](#6-интерфейсы)
7. [Модели данных](#7-модели-данных)
8. [Состояния](#8-состояния)
9. [Ключевые сценарии](#9-ключевые-сценарии)
10. [Навигация](#10-навигация)
11. [Было и стало](#11-было-и-стало)
12. [Уточнения ADR, найденные при проектировании и реализации](#12-уточнения-adr-найденные-при-проектировании-и-реализации)

## 1. Допущения

Схема опирается на два решения, по которым ещё нужно подтверждение преподавателя:

| Допущение | На чём держится | Что изменится, если ответ «нет» |
|---|---|---|
| `FakeApi` можно менять: добавить ключ идемпотентности, коды ошибок, проверку адреса и второго демо-пользователя | ADR-006 | очередь доставки останется, но защита от дублей на сервере пропадёт; дубли будут убираться при синхронизации сравнением полей (вариант 1 из ADR-006) |
| зависимости описываются вручную, без Hilt | ADR-002 | интерфейсы и модули не изменятся; поменяется только способ сборки графов в `:app` |

Остальная схема от этих ответов не зависит.

## 2. Общая схема

```mermaid
flowchart TD
  subgraph app[":app – сборка приложения"]
    Application["CityServicesApplication"]
    AppGraph["AppGraph<br/>живёт весь процесс"]
    SessionManager["SessionManager"]
    UserGraph["UserGraph<br/>живёт один сеанс"]
    Root["CityServicesRoot<br/>корень навигации"]
  end

  subgraph features["Модули экранов"]
    Auth[":feature:auth"]
    Catalog[":feature:catalog"]
    Requests[":feature:requests"]
    Notifications[":feature:notifications"]
  end

  DS[":core:designsystem<br/>тема и общие элементы"]
  Domain[":core:domain<br/>модели, интерфейсы, правила"]
  Data[":core:data<br/>Room, DataStore, FakeApi,<br/>хранилища, очередь, синхронизация"]

  Application --> AppGraph
  AppGraph --> SessionManager
  SessionManager --> UserGraph
  Root --> SessionManager

  app --> features
  app --> Data
  features --> Domain
  features --> DS
  DS --> Domain
  Data --> Domain
```

Главные правила схемы:

- **Домен в центре.** От `:core:domain` зависят все, а сам он не зависит ни от кого, даже от Android.
- **Экраны не видят данные.** Модули экранов знают только доменные интерфейсы. Реализации им передаёт `:app`.
- **`:app` – единственное место, которое знает обо всём.** Здесь создаются графы, и здесь собирается навигация.

## 3. Модули и их границы

| Модуль | Тип | Что внутри | Зависит от | Чего в нём быть не может |
|---|---|---|---|---|
| `:core:domain` | чистый Kotlin (JVM) | доменные модели, типы идентификаторов, интерфейсы хранилищ, `RequestSync`, `Analytics`, сценарии использования, `StatusRules`, `RequestValidator` | – | Android SDK, Room, Compose, сетевые модели |
| `:core:data` | библиотека Android | Room (сущности, DAO, база), DataStore, `CityApi` и `FakeApi`, сетевые модели, преобразователи, реализации хранилищ, очередь доставки, синхронизация, `LogcatAnalytics`, `DataGraph` | `:core:domain` | экраны, ViewModel; всё, кроме `DataGraph`, объявлено `internal` |
| `:core:designsystem` | библиотека Android | тема, `StatusBadge`, `ServiceCard`, `TimeFormat`, подписи статусов и тексты ошибок | `:core:domain` | бизнес-логика, обращение к данным |
| `:feature:auth` | библиотека Android | экран входа, `LoginViewModel` | domain, designsystem | другие feature-модули, `:core:data` |
| `:feature:catalog` | библиотека Android | каталог, карточка услуги и форма заявки, их ViewModel | domain, designsystem | то же |
| `:feature:requests` | библиотека Android | история заявок, `RequestsViewModel` | domain, designsystem | то же |
| `:feature:notifications` | библиотека Android | уведомления, `NotificationsViewModel` | domain, designsystem | то же |
| `:app` | приложение Android | `CityServicesApplication`, `MainActivity`, `AppGraph`, `UserGraph`, `SessionManager`, корень навигации | все модули | бизнес-логика и работа с данными (только сборка) |

Как соблюдение границ проверяется (ADR-008):

- `:core:domain` подключён как JVM-модуль, поэтому импорт Android не скомпилируется;
- модули экранов не подключают `:core:data`, поэтому импорт DAO или `FakeApi` не скомпилируется;
- сетевые модели и сущности объявлены `internal`, поэтому за пределами `:core:data` их не видно;
- запрет на зависимости между модулями экранов (R16) и правила R1–R10 проверяются автоматически в CI; правила R11–R15 – необязательная часть, в `analyze.py` не реализованы.

## 4. Области жизни объектов

Каждый объект принадлежит одной из трёх областей жизни. Область определяет, когда объект создаётся и когда уничтожается (ADR-002).

```mermaid
flowchart LR
  subgraph proc["Процесс приложения – AppGraph"]
    DB[(AppDatabase)]
    Api["CityApi и FakeApi"]
    Store[DataStore сеанса]
    An[Analytics]
    SessRepo[SessionRepository]
    Cat[CatalogRepository]
    WM[WorkManager + OutboxWorker]
    SM[SessionManager]
  end
  subgraph sess["Сеанс пользователя – UserGraph"]
    Req[RequestRepository]
    Not[NotificationRepository]
    Sync[RequestSync + опрос]
    Sched[OutboxScheduler]
    VMS[ViewModelStore экранов сеанса]
  end
  subgraph screen["Экран – запись в стеке навигации"]
    VM[ViewModel экрана]
  end
  SM -- "вход: создаёт" --> sess
  SM -- "выход: close()" --> sess
  sess --> proc
  screen --> sess
```

| Область | Создаётся | Уничтожается | Что в ней | Почему здесь |
|---|---|---|---|---|
| процесс (`AppGraph`) | в `CityServicesApplication.onCreate()` | вместе с процессом | база данных, сетевой клиент, DataStore, аналитика, каталог, `SessionRepository`, WorkManager, `SessionManager` | эти объекты не зависят от пользователя |
| сеанс (`UserGraph`) | когда `SessionRepository.session` выдаёт пользователя | при выходе (`close()`) | хранилища заявок и уведомлений с `UserId` в конструкторе, синхронизация и опрос, планировщик очереди, `ViewModelStore` экранов сеанса | эти объекты работают с данными одного пользователя и не должны пережить его выход (П3, П5) |
| экран | при открытии экрана | при уходе с экрана или при закрытии сеанса | ViewModel экрана | состояние экрана нужно только этому экрану |

Отдельный случай – `OutboxWorker`. WorkManager запускает его даже после закрытия приложения, поэтому он живёт в области процесса. Он не держит ссылок на `UserGraph`. Он берёт номер пользователя из `SessionRepository` и отправляет только заявки текущего пользователя. Если никто не вошёл, задача ничего не делает: заявки ждут следующего входа этого же пользователя (ADR-006).

## 5. Компоненты и их обязанности

### 5.1. Слой данных (`:core:data`)

| Компонент | Обязанность | Что пишет (единственный хозяин, ADR-003) | Закрывает |
|---|---|---|---|
| `AppDatabase` | Room, версия 2, таблицы `requests` и `notifications`; при смене структуры база пересоздаётся | – | – |
| `RequestDao`, `NotificationDao` | запросы к таблицам; все чтения отбираются по `userId` | – | П3 |
| `FakeApi` | имитация сервера с изменениями из раздела 6.3 | – | П11 |
| преобразователи (`*Mapper`) | DTO ↔ сущность ↔ доменная модель; разбор статуса и проверка ответа сервера | – | А3, П10 |
| `SessionRepositoryImpl` | вход через `CityApi`, хранение сеанса в DataStore, выход | DataStore сеанса | А2 |
| `CatalogRepositoryImpl` | загрузка каталога и хранение в памяти | `CatalogState` | – |
| `RoomRequestRepository` | чтение заявок пользователя, создание новой заявки в очереди | новые строки `requests` | П1, П3 |
| `OutboxScheduler` | ставит уникальную задачу WorkManager | – | П2 |
| `OutboxSender` | отправляет ожидающие заявки с ключом идемпотентности | `serverId`, `delivery`, `rejectReason` | П1, П2 |
| `OutboxWorker` | задача WorkManager: вызывает `OutboxSender`, пока очередь не опустеет | – | П2 |
| `OutboxReconciler` | при создании сеанса ставит задачу, если остались ожидающие заявки | – | П2 |
| `RequestSyncImpl` | опрос сервера по правилам ADR-007, сопоставление заявок, смена статусов, создание уведомлений в одной транзакции | `status` заявок, новые строки `notifications`, строки серверных заявок | П5, П7 |
| `PollingUpdatesSource` | источник обновлений через опрос; позже заменяется на push | – | – |
| `RoomNotificationRepository` | чтение уведомлений, счётчик непрочитанных, отметка о прочтении | `isRead` | П7 |
| `LogcatAnalytics` | запись событий аналитики в журнал Android | – | П12 |
| `DataGraph` | единственный публичный «вход» в модуль: создаёт реализации по запросу `:app` | – | А6 |

### 5.2. Доменный слой (`:core:domain`)

| Компонент | Обязанность | Закрывает |
|---|---|---|
| модели и типы идентификаторов | описание предметной области без библиотек | А3 |
| `StatusRules` | допустимые переходы статуса, классификация перехода «вперёд / через шаг / назад» | ADR-007 |
| `RequestValidator` | проверка комментария и адреса; возвращает типы ошибок, а не текст | П4 |
| `LoginUseCase` | проверка полей входа и вызов `SessionRepository.login()` | – |
| `SubmitRequestUseCase` | проверка заявки и постановка её в очередь | П4 |
| интерфейсы хранилищ, `RequestSync`, `Analytics` | договорённости, которые реализует `:core:data` | А1, А6 |

### 5.3. Экраны (`:feature:*`)

| Экран | ViewModel | Зависимости ViewModel | Состояние |
|---|---|---|---|
| вход | `LoginViewModel` | `LoginUseCase` | `LoginUiState` |
| каталог | `CatalogViewModel` | `CatalogRepository`, `NotificationRepository` (счётчик), `SessionRepository` (имя, выход), `Analytics` | `CatalogUiState` |
| карточка услуги и форма | `ServiceDetailViewModel` | `SavedStateHandle` (`serviceId`), `CatalogRepository`, `SubmitRequestUseCase` | `ServiceDetailUiState` |
| история заявок | `RequestsViewModel` | `RequestRepository`, `RequestSync` | `RequestsUiState` |
| уведомления | `NotificationsViewModel` | `NotificationRepository` | `NotificationsUiState` |

Каждый экран состоит из пяти частей (ADR-004): состояние (`XxxUiState`), чистая функция расчёта состояния, ViewModel, `XxxRoute` (получает ViewModel) и `XxxScreen` (получает только состояние и обработчики).

### 5.4. Сборка (`:app`)

| Компонент | Обязанность |
|---|---|
| `CityServicesApplication` | создаёт `AppGraph`, отдаёт WorkManager свою `WorkerFactory` |
| `AppGraph` | объекты области процесса; создаёт `DataGraph` |
| `SessionManager` | следит за `SessionRepository.session`, создаёт и закрывает `UserGraph`, отдаёт `SessionState` |
| `UserGraph` | объекты области сеанса, фабрики ViewModel экранов сеанса, `ViewModelStore` сеанса |
| `CityServicesRoot` | выбирает набор экранов по `SessionState` и собирает граф навигации |

## 6. Интерфейсы

### 6.1. Доменные интерфейсы (`:core:domain`)

```kotlin
interface SessionRepository {
    val session: Flow<Session?>                       // null – никто не вошёл
    suspend fun login(username: String, password: String): Outcome<Session, LoginError>
    suspend fun logout()
}

interface CatalogRepository {
    val state: StateFlow<CatalogState>
    suspend fun refresh(): Outcome<Unit, DataError>
    fun getById(id: ServiceId): CityService?
}

interface RequestRepository {                        // создаётся с UserId (ADR-002)
    fun observeMine(): Flow<List<ServiceRequest>>
    suspend fun enqueue(draft: RequestDraft): RequestId
}

interface NotificationRepository {                   // создаётся с UserId
    fun observe(): Flow<List<Notification>>
    val unreadCount: Flow<Int>
    suspend fun markRead(id: NotificationId)
}

interface RequestSync {                              // живёт в области сеанса
    val status: StateFlow<SyncStatus>
    fun refreshNow()                                 // только ставит запрос опроса, не ждёт ответа
}

interface Analytics {
    fun track(event: AnalyticsEvent)
}
```

Сценарии использования:

```kotlin
class LoginUseCase(private val sessions: SessionRepository) {
    suspend operator fun invoke(username: String, password: String): Outcome<Session, LoginError>
}

class SubmitRequestUseCase(                          // проверка – RequestValidator.validate()
    private val requests: RequestRepository,
    private val analytics: Analytics,
) {
    suspend operator fun invoke(draft: RequestDraft): Outcome<RequestId, List<ValidationError>>
}
```

Результаты и ошибки:

```kotlin
sealed interface Outcome<out T, out E> {
    data class Success<T>(val value: T) : Outcome<T, Nothing>
    data class Failure<E>(val error: E) : Outcome<Nothing, E>
}

sealed interface DataError {
    data object Offline : DataError
    data object Timeout : DataError
    data class Contract(val detail: String) : DataError
}

sealed interface LoginError {
    data object EmptyFields : LoginError
    data object InvalidCredentials : LoginError
    data object ServerUnavailable : LoginError
    data class Network(val error: DataError) : LoginError
}

enum class ValidationError { COMMENT_EMPTY, COMMENT_TOO_SHORT, ADDRESS_EMPTY }

sealed interface SyncStatus {
    data object Idle : SyncStatus
    data object Running : SyncStatus
    data class Failed(val error: DataError) : SyncStatus
}

sealed interface AnalyticsEvent {
    data class LoginSucceeded(val userId: UserId) : AnalyticsEvent
    data object LoginFailed : AnalyticsEvent
    data class ServiceOpened(val id: ServiceId) : AnalyticsEvent
    data class RequestQueued(val id: RequestId) : AnalyticsEvent
    data class RequestDelivered(val id: RequestId) : AnalyticsEvent
    data class RequestRejected(val id: RequestId) : AnalyticsEvent
    data class StatusChanged(val id: RequestId, val to: RequestStatus) : AnalyticsEvent
    data class ContractViolation(val field: String, val value: String) : AnalyticsEvent
}
```

Тексты ошибок для пользователя хранятся в `:core:designsystem` и выбираются по типу ошибки. Слой данных текстов не возвращает.

### 6.2. Внутренние интерфейсы слоя данных (`:core:data`, `internal`)

```kotlin
internal interface CityApi {
    suspend fun login(username: String, password: String): AuthDto
    suspend fun getServices(): List<ServiceDto>
    suspend fun getRequests(userId: Long): List<RequestDto>
    suspend fun createRequest(body: CreateRequestDto): RequestDto   // ключ идемпотентности внутри body
}

internal interface RequestUpdatesSource {           // сейчас опрос, позже push (ADR-007)
    fun updates(): Flow<List<RequestDto>>
}

@Dao internal interface RequestDao {
    @Query("SELECT * FROM requests WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long): Flow<List<RequestEntity>>
    @Query("SELECT * FROM requests WHERE userId = :userId AND delivery = 'PENDING'")
    suspend fun pendingForUser(userId: Long): List<RequestEntity>
    @Insert suspend fun insert(entity: RequestEntity)              // вызывает только RoomRequestRepository.enqueue
    @Query("UPDATE requests SET serverId = :serverId, delivery = :delivery, rejectReason = :reason WHERE id = :id")
    suspend fun updateDelivery(id: String, serverId: Long?, delivery: String, reason: String?)   // только OutboxSender
    @Query("UPDATE requests SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)            // только RequestSyncImpl
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFromServer(entity: RequestEntity)             // только RequestSyncImpl
}

@Dao internal interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long): Flow<List<NotificationEntity>>
    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0")
    fun unreadCount(userId: Long): Flow<Int>
    @Insert(onConflict = OnConflictStrategy.IGNORE)                 // уникальный индекс защищает от дублей
    suspend fun insert(entity: NotificationEntity)
    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id AND userId = :userId")
    suspend fun markRead(id: Long, userId: Long)
}
```

Публичный вход в модуль:

```kotlin
class DataGraph(context: Context) {
    val sessionRepository: SessionRepository
    val catalogRepository: CatalogRepository
    val analytics: Analytics
    val workerFactory: WorkerFactory
    fun requestRepository(userId: UserId): RequestRepository
    fun notificationRepository(userId: UserId): NotificationRepository
    fun requestSync(userId: UserId, scope: CoroutineScope): RequestSync
    suspend fun reconcileOutbox(userId: UserId)
}
```

### 6.3. Изменения договорённости с сервером (`FakeApi`)

| Изменение | Зачем | ADR |
|---|---|---|
| `createRequest` принимает `clientRequestId`; сервер хранит словарь «ключ → заявка» и при повторе возвращает существующую заявку | повтор отправки не создаёт дубль на сервере | 006 |
| `RequestDto` содержит `clientRequestId` (у демо-заявок `null`) | сопоставление серверных и локальных заявок | 006, 007 |
| адрес без цифры отклоняется ошибкой `ApiError.Rejected(reason)` | воспроизводимое состояние «отклонена» | 006 |
| `AuthDto` содержит код ошибки (`INVALID_CREDENTIALS`, `UNAVAILABLE`) вместо готового текста | слой данных переводит ответ в `LoginError` без разбора строк | 003 |
| у каждого метода свой счётчик сбоев | сбои воспроизводимы, тесты не зависят от порядка | 006 (П11) |
| второй демо-пользователь с `id = 2` | проверка смены пользователя; демо-заявка для него уже есть | 002 |

Задержки ответов, автоматическая смена статусов и сами правила сбоев (каждый 5-й `createRequest`, 7-й `getServices`, 11-й `login`, 13-й `getRequests`) не меняются.

### 6.4. Сборка в `:app`

```kotlin
class AppGraph(app: Application) {
    val data = DataGraph(app)
    val appScope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val sessionManager = SessionManager(appScope, data.sessionRepository) { session -> UserGraph(session, this) }
}

sealed interface SessionState {
    data object Restoring : SessionState
    data object LoggedOut : SessionState
    data class LoggedIn(val graph: UserGraph) : SessionState
}

class SessionManager(
    scope: CoroutineScope,
    private val sessions: SessionRepository,
    private val createGraph: (Session) -> UserGraph,
) {
    val state: StateFlow<SessionState>   // при смене пользователя закрывает старый UserGraph и создаёт новый
    suspend fun logout()                 // sessions.logout(); состояние станет LoggedOut после очистки DataStore
}

class UserGraph(val session: Session, app: AppGraph) : ViewModelStoreOwner, Closeable {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val requests: RequestRepository
    val notifications: NotificationRepository
    val sync: RequestSync
    override val viewModelStore = ViewModelStore()
    val viewModelFactory: ViewModelProvider.Factory   // создаёт ViewModel экранов сеанса
    override fun close() { scope.cancel(); viewModelStore.clear() }
}
```

## 7. Модели данных

### 7.1. Доменные модели (`:core:domain`)

```kotlin
@JvmInline value class UserId(val value: Long)
@JvmInline value class ServiceId(val value: Long)
@JvmInline value class RequestId(val value: String)          // UUID или "server-<номер>"
@JvmInline value class ServerRequestId(val value: Long)
@JvmInline value class NotificationId(val value: Long)

data class Session(val userId: UserId, val username: String, val displayName: String)

data class CityService(val id: ServiceId, val title: String, val description: String, val category: String)

enum class RequestStatus { CREATED, ACCEPTED, IN_PROGRESS, DONE }
enum class DeliveryState { PENDING, DELIVERED, REJECTED }

data class ServiceRequest(
    val id: RequestId,
    val serverId: ServerRequestId?,
    val serviceId: ServiceId,
    val comment: String,
    val address: String,
    val createdAt: Instant,
    val status: RequestStatus,
    val delivery: DeliveryState,
    val rejectReason: String?,
)

data class RequestDraft(val serviceId: ServiceId, val comment: String, val address: String)

data class Notification(
    val id: NotificationId,
    val requestId: RequestId,
    val from: RequestStatus,
    val to: RequestStatus,
    val createdAt: Instant,
    val isRead: Boolean,
)

sealed interface CatalogState {
    data object Loading : CatalogState
    data class Loaded(val services: List<CityService>) : CatalogState
    data class Failed(val error: DataError) : CatalogState
}
```

Все доменные модели неизменяемы: в них нет `var` (правило R11; необязательная часть, в `analyze.py` не реализовано).

### 7.2. Сетевые модели (`:core:data`, `internal`)

| Модель | Поля | Примечание |
|---|---|---|
| `AuthDto` | `success`, `userId: Long`, `displayName`, `errorCode: String?` | код ошибки вместо текста |
| `ServiceDto` | `id: Long`, `title`, `description`, `category` | без изменений по смыслу |
| `RequestDto` | `id: Long`, `clientRequestId: String?`, `userId: Long`, `serviceId: Long`, `status: String`, `comment`, `address`, `createdAt: Long` | статус строкой, как присылает сервер |
| `CreateRequestDto` | `clientRequestId: String`, `userId: Long`, `serviceId: Long`, `comment`, `address` | тело запроса на создание |

### 7.3. Таблицы базы данных (`:core:data`, `internal`)

```mermaid
erDiagram
  REQUESTS ||--o{ NOTIFICATIONS : "requestId"
  REQUESTS {
    string id PK "UUID или server-номер"
    long serverId "может быть пустым"
    long userId "индекс"
    long serviceId
    string comment
    string address
    long createdAt "миллисекунды"
    string status "CREATED, ACCEPTED, IN_PROGRESS, DONE"
    string delivery "PENDING, DELIVERED, REJECTED"
    string rejectReason "может быть пустым"
  }
  NOTIFICATIONS {
    long id PK "автоматически"
    long userId "индекс"
    string requestId FK
    string fromStatus
    string toStatus
    long createdAt
    boolean isRead
  }
```

- Уникальный индекс `notifications(requestId, toStatus)` не даёт создать два уведомления об одном переходе.
- Сеанс хранится в DataStore: `userId`, `username`, `displayName`.
- Версия базы – 2. Старая база содержит только копию данных, поэтому при обновлении она пересоздаётся без миграции (ADR-006).

### 7.4. Преобразования между моделями

| Откуда | Куда | Где | Что проверяется |
|---|---|---|---|
| `RequestDto` | `RequestEntity` | `RequestSyncImpl` | статус – одно из 4 значений; иначе статус не меняется и отправляется `ContractViolation` |
| `RequestEntity` | `ServiceRequest` | хранилище заявок | строки статуса и доставки переводятся в перечисления, числа – в типы идентификаторов |
| `RequestDraft` | `RequestEntity` | `RoomRequestRepository.enqueue` | создаётся UUID, `status = CREATED`, `delivery = PENDING` |
| `RequestEntity` | `CreateRequestDto` | `OutboxSender` | `clientRequestId = id` |
| `ServiceDto` | `CityService` | `CatalogRepositoryImpl` | – |
| `AuthDto` | `Session` / `LoginError` | `SessionRepositoryImpl` | код ошибки переводится в `LoginError` |
| `NotificationEntity` | `Notification` | хранилище уведомлений | – |

Ключ заявки при синхронизации: `clientRequestId`, если он есть, иначе `"server-" + id`. Такой ключ всегда одинаковый, поэтому повторный опрос не создаёт дублей (ADR-007).

## 8. Состояния

### 8.1. Статус заявки (работа городской службы)

```mermaid
stateDiagram-v2
  [*] --> CREATED
  CREATED --> ACCEPTED
  ACCEPTED --> IN_PROGRESS
  IN_PROGRESS --> DONE
  DONE --> [*]
```

Статус меняет только сервер. `StatusRules` классифицирует переход, который пришёл с сервера:

| Переход | Действие |
|---|---|
| вперёд на один шаг | записать статус и создать уведомление |
| вперёд через шаг (опрос пропустил промежуточный статус) | записать статус и создать одно уведомление |
| назад | статус не менять, отправить `ContractViolation` (раздел 12) |
| неизвестная строка | статус не менять, отправить `ContractViolation` |

### 8.2. Доставка заявки (путь до сервера)

```mermaid
stateDiagram-v2
  [*] --> PENDING: enqueue() – запись в Room
  PENDING --> DELIVERED: сервер вернул заявку
  PENDING --> PENDING: нет сети, тайм-аут, ошибка сервера – повтор
  PENDING --> REJECTED: сервер отклонил адрес
  DELIVERED --> [*]
```

Состояние «отправляется» в базе не хранится. Если приложение остановится во время отправки, заявка останется `PENDING` и уйдёт повторно с тем же ключом.

### 8.3. Сеанс

```mermaid
stateDiagram-v2
  [*] --> Restoring
  Restoring --> LoggedOut: в DataStore нет сеанса
  Restoring --> LoggedIn: сеанс восстановлен
  LoggedOut --> LoggedIn: login() успешен – создаётся UserGraph
  LoggedIn --> LoggedOut: logout() завершён – UserGraph.close()
```

### 8.4. Состояния экранов

| Экран | Состояние |
|---|---|
| вход | `Editing(username, password, error: LoginError?)`, `Submitting` |
| каталог | `Loading`, `Content(displayName, services, unreadCount, error: DataError?)`, `Failed(error)` |
| карточка услуги | `Loading`, `Form(service, comment, address, errors: List<ValidationError>, isSubmitting)`, `Queued(requestId)`, `NotFound`, `LoadFailed(error)` |
| история заявок | `Loading`, `Empty(filter, syncError)`, `Content(items, filter, isRefreshing, syncError)` |
| уведомления | `Loading`, `Empty`, `Content(items)` |

`Queued` – результат, после которого экран переходит к истории заявок и сообщает ViewModel, что результат обработан (ADR-004).

## 9. Ключевые сценарии

### 9.1. Вход и выход

```mermaid
sequenceDiagram
  actor U as Пользователь
  participant L as LoginViewModel
  participant UC as LoginUseCase
  participant SR as SessionRepository
  participant SM as SessionManager
  participant R as CityServicesRoot
  U->>L: «Войти»
  L->>UC: invoke(логин, пароль)
  UC->>SR: login()
  SR->>SR: CityApi.login(), запись в DataStore
  SR-->>SM: session = Session(...)
  SM->>SM: создать UserGraph
  SM-->>R: state = LoggedIn(graph)
  R->>R: показать экраны сеанса
  Note over U,R: Выход
  U->>SM: «Выйти» (через CatalogViewModel)
  SM->>SR: logout() – очистка DataStore
  SR-->>SM: session = null
  SM->>SM: UserGraph.close(): остановить опрос и подписки, удалить ViewModel
  SM-->>R: state = LoggedOut
```

Экран входа появляется только после очистки сеанса, а не сразу по нажатию (исправление из ADR-005).

### 9.2. Отправка заявки, ответ потерян

```mermaid
sequenceDiagram
  actor U as Пользователь
  participant VM as ServiceDetailViewModel
  participant UC as SubmitRequestUseCase
  participant RR as RequestRepository
  participant DB as Room
  participant W as OutboxWorker / OutboxSender
  participant API as FakeApi
  U->>VM: «Создать заявку»
  VM->>UC: invoke(черновик)
  UC->>UC: RequestValidator: комментарий и адрес
  UC->>RR: enqueue()
  RR->>DB: INSERT (id = UUID, PENDING)
  RR->>W: OutboxScheduler.schedule()
  UC-->>VM: Success(requestId)
  VM-->>U: переход к истории, заявка «Ожидает отправки»
  W->>API: createRequest(clientRequestId = UUID)
  API->>API: заявка 100005 создана
  API--xW: ответ потерян (IOException)
  W->>W: повтор через паузу
  W->>API: createRequest(тот же UUID)
  API-->>W: уже есть: заявка 100005
  W->>DB: serverId = 100005, DELIVERED
  DB-->>U: экран обновился сам: «Доставлена»
```

Пользователь не ждёт сеть: экран переходит к истории сразу после проверки полей.

### 9.3. Обновление статуса и уведомление

```mermaid
sequenceDiagram
  participant P as Опрос (RequestSyncImpl)
  participant API as FakeApi
  participant DB as Room
  participant S as Экраны
  P->>P: приложение на экране и есть активные заявки?
  P->>API: getRequests(userId)
  API-->>P: список заявок
  P->>P: сопоставить по ключу, StatusRules: какой переход
  P->>DB: одна транзакция: статус + уведомление
  DB-->>S: каталог (счётчик), история, уведомления обновились сами
```

## 10. Навигация

```mermaid
flowchart LR
  subgraph auth["Без сеанса"]
    Login["Login"]
  end
  subgraph session["Сеанс (NavHost, ViewModelStore в UserGraph)"]
    Catalog["Catalog<br/>стартовый"]
    Detail["ServiceDetail(serviceId)"]
    Requests["Requests"]
    Notifications["Notifications"]
    Catalog --> Detail
    Catalog --> Requests
    Catalog --> Notifications
    Detail -- "заявка в очереди" --> Requests
  end
  Login -. "смена SessionState" .-> Catalog
  Catalog -. "выход: смена SessionState" .-> Login
```

- Пунктир – это не переход по навигации, а смена состояния сеанса. Корень показывает другой набор экранов.
- Модули экранов не знают маршрутов друг друга: переходы передаются им лямбдами, граф собирает `:app`.
- Маршруты – классы с параметрами строгих типов; передаётся идентификатор, а не объект.

## 11. Было и стало

### 11.1. Структура

| Было | Стало |
|---|---|
| один модуль `:app`, 12 пакетов | 8 модулей с проверяемыми границами |
| `ServiceLocator` – создаёт всё и делает всё | `AppGraph` и `UserGraph` создают объекты; логика – в хранилищах и сценариях использования |
| `AppState` – общее изменяемое состояние | состояние сеанса – в `SessionManager`, данные – в Room, состояние экрана – в его ViewModel |
| `RequestResponse` для сервера, базы и экрана | сетевая модель, сущность базы и доменная модель |
| навигация строками, аргумент в `AppState.selectedService` | корень по `SessionState`, маршруты с параметрами |
| опрос в `LaunchedEffect` корневого экрана | опрос в области сеанса, только при необходимости |

### 11.2. Какая часть схемы закрывает каждую проблему

| Проблема | Компонент новой схемы |
|---|---|
| П1 дубль заявки | `RoomRequestRepository.enqueue` (UUID), `OutboxSender` (ключ), `RequestSyncImpl` (сопоставление по ключу) |
| П2 нет повторной отправки | `OutboxWorker`, `OutboxReconciler` |
| П3 чужие заявки | `UserId` в конструкторе хранилищ, запросы DAO с отбором по `userId` |
| П4 адрес не проверяется | `RequestValidator` в `SubmitRequestUseCase` |
| П5 опрос в интерфейсе | `RequestSyncImpl` в области сеанса |
| П6 запись во время отрисовки | маршрут `ServiceDetail(serviceId)` |
| П7 уведомления в памяти | таблица `notifications`, `markRead` |
| П8 списки без ключей | ключи по `RequestId`, `ServiceId`, `NotificationId` |
| П9 фильтрация при отрисовке | функция расчёта состояния в `RequestsViewModel` |
| П10 незнакомый статус | преобразователь `RequestDto → RequestEntity`, `ContractViolation` |
| П11 общий счётчик сбоев | отдельные счётчики в `FakeApi` |
| П12 аналитика без интерфейса | `Analytics` в домене, `LogcatAnalytics` в данных |

### 11.3. Ожидаемые показатели

Это цели для этапа 4. Столбец «Фактически» измерен на готовом коде 19.11.2026 (задача 16 плана этапа 4).

| Показатель | Было | Ожидается | Фактически |
|---|---|---|---|
| нарушений правил R1–R10 | 10 | 0 | 0 (`python3 tools/arch/analyze.py --strict`, код возврата 0) |
| файлов, зависящих от общей модели `Models.kt` | 14 из 22 (64 %) | общей модели нет; сетевые модели и сущности видны только внутри `:core:data` | 0: `Models.kt` удалён; DTO, сущности, DAO и `FakeApi` объявлены `internal` в `:core:data` |
| экранов, которые обращаются к инфраструктуре напрямую | 5 из 5 (4 вызывают `ServiceLocator`, 2 читают `AppState`) | 0 | 0 из 5: модули экранов зависят только от `:core:domain` и `:core:designsystem`, `ServiceLocator` и `AppState` удалены |
| запросов к серверу в час, когда все заявки выполнены | 120 | 0 | 0: тест `PollingUpdatesSourceTest` «нет запросов, если все заявки выполнены» |
| модульных тестов, которые падают | 3 из 16 | 0 | 0 из 209 (Gradle) и 0 из 29 (тесты анализатора) |

## 12. Уточнения ADR, найденные при проектировании и реализации

Эти уточнения не меняют принятых решений, а дописывают детали, которых в ADR не хватало.

| ADR | Уточнение | Причина |
|---|---|---|
| 002, 003 | Вход выполняет доменный интерфейс `SessionRepository` (реализация в `:core:data`). `SessionManager` в `:app` только следит за ним и управляет графами | в ADR-003 `LoginUseCase` вызывал `SessionManager`, а домен не может зависеть от `:app` |
| 003 | Сеанс в DataStore пишет `SessionRepositoryImpl`, а не `SessionManager` | то же; хозяин сеанса остаётся один |
| 003 | Ошибки входа – отдельный тип `LoginError`; `FakeApi` возвращает код ошибки вместо текста | без кода слою данных пришлось бы разбирать русские строки |
| 001, 006 | В сущности заявки добавлено поле `rejectReason` | экран должен показать причину отказа (таблица сбоев ADR-006) |
| 004 | Перечень состояний всех пяти экранов (раздел 8.4) | в ADR был подробно описан только экран заявок |
| 006 | `OutboxWorker` отправляет только заявки текущего пользователя и ничего не делает без сеанса | WorkManager живёт дольше сеанса, а заявки после выхода должны ждать входа того же пользователя |
| 007 | `RequestUpdatesSource` кроме `updates()` отдаёт `status: StateFlow<SyncStatus>` и `refreshNow()`; `RequestSyncImpl` берёт их у источника | состояние запроса и внеочередной опрос зависят от способа получения данных: у push они будут другими |
| 007 | `apply()` выполняется в транзакции через интерфейс `TransactionRunner` (`RoomTransactionRunner` – `withTransaction`); в `RequestDao` добавлен `listForUser(userId)` | одна транзакция охватывает две таблицы, а JVM-тесты подменяют транзакцию фейком |
| 007 | `refreshNow()` опрашивает сервер при любых условиях политики, даже без активных заявок | при первом входе в базе нет заявок; без этого демо-заявки сервера не появились бы никогда |
| 007 | Заявка с доставкой `REJECTED` не считается активной для политики опроса | сервер её не принял, её статус не изменится |
| 002, 005 | `UserGraph` получает зависимости явно (`session`, хранилища, `analytics`, фабрику `RequestSync` от scope сеанса, `reconcileOutbox`), а не `AppGraph`; собирает его `AppGraph.createUserGraph()`. Фабрики ViewModel – см. строку «002, 004» ниже | граф и `close()` проверяются на JVM без `Application` и `DataGraph` |
| 002 | `SessionManager` пересоздаёт `UserGraph`, только если сеанс в DataStore изменился (`distinctUntilChanged`); старый граф закрывается до публикации нового состояния | повтор того же значения из DataStore не должен останавливать опрос и удалять ViewModel |
| 005 | Маршруты `@Serializable` объявляет модуль своего экрана (`Catalog`, `ServiceDetail(serviceId: Long)` – `:feature:catalog`, `Requests`, `Notifications`), а не `:app`. `serviceId` читается в destination через `NavBackStackEntry.toRoute()` и передаётся фабрике `UserGraph.serviceDetailViewModelFactory(serviceId)`; `ServiceDetailViewModel` получает `ServiceId` в конструкторе, а не `SavedStateHandle`. Вход показывается без `NavHost` | `composable<T>` в функции `NavGraphBuilder` модуля требует класс маршрута; `:app` знает все модули, а модули экранов друг друга – нет. Аргументы записи стека переживают остановку процесса так же, как `SavedStateHandle`, а ViewModel проверяется на JVM без Android |
| 001, 008 | `DataGraph.reconcileOutbox(userId)` вместо `outboxReconciler(userId): OutboxReconciler`. Реализации доменных интерфейсов (`RoomRequestRepository`, `SessionRepositoryImpl` и др.) тоже объявлены `internal`: наружу из `:core:data` выходит только `DataGraph` и доменные интерфейсы, которые он возвращает | публичная функция не может вернуть `internal`-тип; `:app` создаёт хранилища только через `DataGraph` |
| 008 | Правило R9 в `analyze.py` проверяет циклы между модулями (по `build.gradle.kts`). Цикл пакетов внутри одного модуля (`domain` ↔ `domain.model`, `data` ↔ `data.sync`) правило не нарушает и показан в отчёте для сведения. Проверку зависимостей между модулями экранов выполняет R16 (раздел 3.1 ADR-008) | модуль – единица сборки и границы; правило этапа 1 о циклах пакетов относилось к одному модулю `:app` |
| 008 | `ServiceCard` находится в `:feature:catalog`, а не в `:core:designsystem` (раздел 3) | карточку услуги показывает только каталог, и она принимает доменный `CityService`; в `:core:designsystem` остались общие `StatusBadge`, `DeliveryBadge`, `CenteredBox` и `RetryMessage` |
| 004 | `LoginUiState.Submitting` хранит `username` и `password` (раздел 8.4) | после ошибки входа форма показывает введённые значения снова |
| 002, 004 | Вместо одной `viewModelFactory` у `UserGraph` своя фабрика для каждого экрана сеанса (`catalogViewModelFactory`, `serviceDetailViewModelFactory(serviceId)`, `requestsViewModelFactory`, `notificationsViewModelFactory`) и `submitRequest`. Фабрика `LoginViewModel` – `AppGraph.loginViewModelFactory` | вход показывается без сеанса, поэтому его ViewModel не может принадлежать `UserGraph`; отдельная фабрика проще проверяется тестом |
| 005 | Выход: `CatalogViewModel` вызывает `SessionRepository.logout()` (раздел 5.3), а не `SessionManager` (раздел 9.1). `SessionManager` видит `session = null`, закрывает `UserGraph` и публикует `LoggedOut`. Метода `SessionManager.logout()` нет | модули экранов не зависят от `:app`; результат тот же: экран входа появляется только после очистки DataStore |
| 006 | Причину отказа присылает сервер (`ApiError.Rejected.reason`); `OutboxSender` записывает её в `rejectReason` без изменений | слой данных сам текстов ошибок не создаёт (требование А10); причина – данные сервера, а не текст ошибки приложения |
| 006 | Задачу отправки ставит `ExistingWorkPolicy.APPEND_OR_REPLACE`, а не `KEEP` (ADR-006, п. 2). Новая задача встаёт в цепочку за работающей | работающая задача могла уже прочитать пустую очередь и завершиться: с `KEEP` новая заявка ждала бы следующего входа. Лишний проход по пустой очереди безопасен благодаря `clientRequestId` |
| 006 | `OutboxSender` отправляет события `RequestDelivered` и `RequestRejected`. Исключение не из сети (`IOException`, `ApiError.Rejected`) выходит из `sendAll()`: задача WorkManager завершается с ошибкой, заявка остаётся `PENDING` до следующей постановки задачи | метрика доставки ADR-006 считается по `RequestDelivered`; ошибку программы нельзя выдавать за сбой сети и повторять бесконечно |
| 006, 008 | `FakeApi` меняет своё состояние под `Mutex` | `OutboxWorker` и опрос статусов вызывают его одновременно из разных потоков |
| 007 | Переход «назад» не меняет локальный статус, только отправляет `ContractViolation` (раздел 8.1) | после записи старого статуса уникальный индекс `(requestId, toStatus)` отбросил бы уведомление о следующем законном шаге вперёд |
| 007 | `RequestSyncImpl` без `Mutex`: ответы применяет один `collect` по очереди. Непредвиденное исключение в `apply()` пропускает этот ответ, исключение источника перезапускает опрос через 30 с; оба отправляют `AnalyticsEvent.UnexpectedError`. У scope сеанса есть `CoroutineExceptionHandler`, который тоже отправляет это событие | ошибка SQLite или программы не должна останавливать опрос до конца сеанса или завершать процесс |
| 002, 005 | `SessionManager` работает на `Dispatchers.Main.immediate` и запускается `AppGraph.start()` после записи `CityServicesApplication.graph` | `UserGraph.close()` очищает `ViewModelStore` на том же потоке, что и композиция; `WorkManager` читает `graph` только после записи поля |
| 005 | `ServiceDetailViewModel` сам вызывает `CatalogRepository.refresh()`, если каталог не загружен; состояние `LoadFailed(error)` и «Повторить» для `LoadFailed` и `NotFound` (раздел 8.4) | после остановки процесса Navigation восстанавливает карточку без экрана каталога, и каталог в памяти никто не загрузил бы |
| 004 | `RequestsUiState.Content` без поля `filters` (в ADR-004 оно есть): экран берёт постоянный список `allFilters`. Фильтры по статусу не показывают заявки, которые отклонил сервер (`REJECTED`): они видны только в «Все» | список фильтров не меняется; отклонённая заявка остаётся в статусе `CREATED`, но сервер её не принимал |
| 001, 004 | Названия статусов – `StatusTexts` в `:core:designsystem`; в `RequestStatus` остались только значения и `fromName()`. `DataError.Server` удалён (раздел 7.1) | тексты для пользователя живут в `:core:designsystem` (требование А10); `FakeApi` не возвращает HTTP-кодов, и `Server` никто не создавал |
| 003 | Нечитаемый файл сеанса DataStore (`IOException`) или сеанс без любого из трёх ключей – это «сеанса нет». Ошибка записи сеанса при входе – `LoginError.Network` | повреждённый файл не должен ронять приложение при запуске, а форма входа – оставаться в `Submitting` |
| 001 | `RequestValidator` считает длину комментария без пробелов по краям | комментарий «   яма     » не должен проходить проверку на 10 символов |
| 001, 007 | `RequestSync.refreshNow()` – обычная функция, а не `suspend`; `SubmitRequestUseCase` вызывает `object RequestValidator` напрямую, без параметра конструктора | `refreshNow()` только ставит запрос опроса в канал; `object` нельзя подменить, параметр ничего не давал |
