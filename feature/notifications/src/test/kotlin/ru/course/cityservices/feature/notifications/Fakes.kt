package ru.course.cityservices.feature.notifications

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.RequestId
import kotlin.time.Instant

// Фейки для JVM-тестов экрана уведомлений

fun notification(
    id: Long,
    from: RequestStatus = RequestStatus.CREATED,
    to: RequestStatus = RequestStatus.ACCEPTED,
    isRead: Boolean = false,
): Notification = Notification(
    id = NotificationId(value = id),
    requestId = RequestId(value = "req-$id"),
    from = from,
    to = to,
    createdAt = Instant.fromEpochSeconds(epochSeconds = id),
    isRead = isRead,
)

/** Хранилище уведомлений с управляемым потоком. markRead только запоминает вызов: поток меняет тест. */
class FakeNotifications(initial: List<Notification> = emptyList()) : NotificationRepository {

    val notifications = MutableStateFlow(value = initial)

    val markReadCalls = mutableListOf<NotificationId>()

    override fun observe(): Flow<List<Notification>> = notifications

    override val unreadCount: Flow<Int> = notifications.map { list -> list.count { item -> !item.isRead } }

    override suspend fun markRead(id: NotificationId) {
        markReadCalls += id
    }
}
