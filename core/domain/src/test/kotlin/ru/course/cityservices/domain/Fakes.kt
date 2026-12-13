package ru.course.cityservices.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.domain.model.Session

// Фейковые реализации доменных интерфейсов для JVM-тестов

/** Записывает события в список, android.util.Log не нужен (П12). */
class FakeAnalytics : Analytics {

    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

/** Возвращает заданный результат входа и запоминает вызовы. */
class FakeSessions(
    private val result: Outcome<Session, LoginError>,
) : SessionRepository {

    val loginCalls = mutableListOf<Pair<String, String>>()

    override val session = MutableStateFlow<Session?>(value = null)

    override suspend fun login(username: String, password: String): Outcome<Session, LoginError> {
        loginCalls += username to password
        if (result is Outcome.Success) {
            session.value = result.value
        }

        return result
    }

    override suspend fun logout() {
        session.value = null
    }
}

/** Ставит заявки в список и выдаёт ключи по порядку. */
class FakeRequests : RequestRepository {

    val enqueued = mutableListOf<RequestDraft>()

    override fun observeMine(): Flow<List<ServiceRequest>> = emptyFlow()

    override suspend fun enqueue(draft: RequestDraft): RequestId {
        enqueued += draft

        return RequestId(value = "req-${enqueued.size}")
    }
}
