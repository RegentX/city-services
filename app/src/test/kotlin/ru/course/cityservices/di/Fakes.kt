package ru.course.cityservices.di

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestSync
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId

// Фейки для JVM-тестов графов и сеанса

val alice = Session(userId = UserId(value = 1), username = "RUT", displayName = "Алиса")
val bob = Session(userId = UserId(value = 2), username = "user2", displayName = "Борис")

/**
 * Поток сеанса как у DataStore: до первого значения ничего не выдаёт (Restoring).
 * logout() ждёт logoutGate, чтобы тест видел состояние до очистки хранилища
 */
class FakeSessions : SessionRepository {

    override val session = MutableSharedFlow<Session?>(replay = 1)

    var logoutGate: CompletableDeferred<Unit>? = null

    override suspend fun login(username: String, password: String): Outcome<Session, LoginError> {
        val signedIn = if (username == bob.username) bob else alice
        session.emit(value = signedIn)

        return Outcome.Success(value = signedIn)
    }

    override suspend fun logout() {
        logoutGate?.await()
        session.emit(value = null)
    }
}

class FakeAnalytics : Analytics {

    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

/** Заявки одного пользователя: запоминает черновики и выдаёт ключи с номером пользователя. */
class FakeRequests(private val userId: UserId) : RequestRepository {

    val enqueued = mutableListOf<RequestDraft>()

    override fun observeMine(): Flow<List<ServiceRequest>> = flowOf(value = emptyList())

    override suspend fun enqueue(draft: RequestDraft): RequestId {
        enqueued += draft

        return RequestId(value = "user${userId.value}-req-${enqueued.size}")
    }
}

class FakeNotifications : NotificationRepository {

    override fun observe(): Flow<List<Notification>> = flowOf(value = emptyList())

    override val unreadCount: Flow<Int> = flowOf(value = 0)

    val marked = mutableListOf<NotificationId>()

    override suspend fun markRead(id: NotificationId) {
        marked += id
    }
}

class FakeCatalog : CatalogRepository {

    override val state = MutableStateFlow<CatalogState>(value = CatalogState.Loading)

    var refreshes = 0

    val requested = mutableListOf<ServiceId>()

    override suspend fun refresh(): Outcome<Unit, DataError> {
        refreshes++

        return Outcome.Success(value = Unit)
    }

    override fun getById(id: ServiceId): CityService? {
        requested += id

        return null
    }
}

/**
 * Опрос как у RequestSyncImpl: запускает задачу в scope сеанса, которую отменяет close().
 * job показывает, жива ли эта задача
 */
class FakeSync(scope: CoroutineScope) : RequestSync {

    override val status: StateFlow<SyncStatus> = MutableStateFlow(value = SyncStatus.Idle)

    val job: Job = scope.launch { awaitCancellation() }

    var refreshes = 0

    override fun refreshNow() {
        refreshes++
    }
}

/**
 * Фабрика UserGraph с фейковыми зависимостями; хранит все созданные графы.
 * Хранилища заявок и уведомлений свои у каждого пользователя, как DataGraph.requestRepository(userId)
 */
class GraphFactory(
    private val dispatcher: CoroutineDispatcher,
    val sessions: FakeSessions = FakeSessions(),
) {

    val requests = mutableMapOf<UserId, FakeRequests>()

    val notifications = mutableMapOf<UserId, FakeNotifications>()

    val catalog = FakeCatalog()

    val analytics = FakeAnalytics()

    val created = mutableListOf<UserGraph>()

    var reconciled = 0

    fun create(session: Session): UserGraph = UserGraph(
        session = session,
        requests = requests.getOrPut(session.userId) { FakeRequests(userId = session.userId) },
        notifications = notifications.getOrPut(session.userId) { FakeNotifications() },
        catalog = catalog,
        sessions = sessions,
        analytics = analytics,
        syncFactory = { scope -> FakeSync(scope = scope) },
        reconcileOutbox = { reconciled++ },
        dispatcher = dispatcher,
    ).also { graph -> created += graph }

    fun closeAll() {
        created.forEach { graph -> graph.close() }
    }
}
