package ru.course.cityservices.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.NotificationDao
import ru.course.cityservices.storage.toDomainOrNull

/** Уведомления одного пользователя. Пишет только isRead (ADR-003). */
internal class RoomNotificationRepository(
    private val userId: UserId,
    private val dao: NotificationDao,
) : NotificationRepository {

    override fun observe(): Flow<List<Notification>> =
        dao.observeForUser(userId = userId.value).map { entities ->
            entities.mapNotNull { entity -> entity.toDomainOrNull() }
        }

    override val unreadCount: Flow<Int> = dao.unreadCount(userId = userId.value)

    override suspend fun markRead(id: NotificationId) {
        dao.markRead(id = id.value, userId = userId.value)
    }
}
