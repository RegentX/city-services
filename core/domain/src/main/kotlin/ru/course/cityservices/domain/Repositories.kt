package ru.course.cityservices.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.domain.model.Session

// Договорённости, которые реализует :core:data (раздел 6.1)

interface SessionRepository {

    /** Текущий сеанс; null – никто не вошёл. */
    val session: Flow<Session?>

    suspend fun login(username: String, password: String): Outcome<Session, LoginError>

    suspend fun logout()
}

interface CatalogRepository {

    val state: StateFlow<CatalogState>

    suspend fun refresh(): Outcome<Unit, DataError>

    fun getById(id: ServiceId): CityService?
}

/** Заявки одного пользователя: реализация создаётся с UserId (ADR-002). */
interface RequestRepository {

    fun observeMine(): Flow<List<ServiceRequest>>

    /** Записывает заявку в очередь отправки и возвращает её ключ. */
    suspend fun enqueue(draft: RequestDraft): RequestId
}

/** Уведомления одного пользователя: реализация создаётся с UserId. */
interface NotificationRepository {

    fun observe(): Flow<List<Notification>>

    val unreadCount: Flow<Int>

    suspend fun markRead(id: NotificationId)
}
