package ru.course.cityservices.feature.catalog

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.SessionRepository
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

// Фейки для JVM-тестов экранов каталога

val alice = Session(userId = UserId(value = 1), username = "RUT", displayName = "Алиса")

val lamp = CityService(
    id = ServiceId(value = 1),
    title = "Уличное освещение",
    description = "Не горит фонарь",
    category = "ЖКХ",
)

val pothole = CityService(
    id = ServiceId(value = 2),
    title = "Ямы на дороге",
    description = "Яма на проезжей части",
    category = "Дороги",
)

/** Каталог с управляемым состоянием: refresh() возвращает refreshResult и ставит nextState. */
class FakeCatalog(initial: CatalogState = CatalogState.Loading) : CatalogRepository {

    override val state = MutableStateFlow(value = initial)

    var refreshResult: Outcome<Unit, DataError> = Outcome.Success(value = Unit)

    var nextState: CatalogState? = null

    var refreshCalls = 0

    override suspend fun refresh(): Outcome<Unit, DataError> {
        refreshCalls++
        nextState?.let { next -> state.value = next }

        return refreshResult
    }

    override fun getById(id: ServiceId): CityService? =
        (state.value as? CatalogState.Loaded)?.services?.firstOrNull { service -> service.id == id }
}

class FakeNotifications(unread: Int = 0) : NotificationRepository {

    override fun observe(): Flow<List<Notification>> = flowOf(value = emptyList())

    override val unreadCount = MutableStateFlow(value = unread)

    override suspend fun markRead(id: NotificationId) = Unit
}

class FakeSessions(session: Session? = alice) : SessionRepository {

    override val session = MutableStateFlow(value = session)

    var logoutCalls = 0

    override suspend fun login(username: String, password: String): Outcome<Session, LoginError> =
        Outcome.Failure(error = LoginError.InvalidCredentials)

    override suspend fun logout() {
        logoutCalls++
        session.value = null
    }
}

class FakeAnalytics : Analytics {

    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

class FakeRequests : RequestRepository {

    val enqueued = mutableListOf<RequestDraft>()

    override fun observeMine(): Flow<List<ServiceRequest>> = flowOf(value = emptyList())

    override suspend fun enqueue(draft: RequestDraft): RequestId {
        enqueued += draft

        return RequestId(value = "req-${enqueued.size}")
    }
}
