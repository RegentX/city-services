package ru.course.cityservices.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.NotificationEntity

class RoomNotificationRepositoryTest {

    private val dao = FakeNotificationDao()

    private fun repository(userId: Long) = RoomNotificationRepository(userId = UserId(value = userId), dao = dao)

    private fun notification(userId: Long, requestId: String, to: String, createdAt: Long) = NotificationEntity(
        userId = userId,
        requestId = requestId,
        fromStatus = "CREATED",
        toStatus = to,
        createdAt = createdAt,
    )

    private suspend fun seed() {
        dao.insert(entity = notification(userId = 1L, requestId = "a", to = "ACCEPTED", createdAt = 1L))
        dao.insert(entity = notification(userId = 2L, requestId = "b", to = "ACCEPTED", createdAt = 2L))
        dao.insert(entity = notification(userId = 1L, requestId = "c", to = "ACCEPTED", createdAt = 3L))
    }

    @Test
    fun `уведомления и счётчик отбираются по пользователю (П3)`() = runTest {
        seed()

        val mine = repository(userId = 1L).observe().first()

        assertEquals(listOf("c", "a"), mine.map { item -> item.requestId.value })
        assertEquals(2, repository(userId = 1L).unreadCount.first())
        assertEquals(1, repository(userId = 2L).unreadCount.first())
    }

    @Test
    fun `markRead отмечает уведомление и уменьшает счётчик`() = runTest {
        seed()
        val repository = repository(userId = 1L)
        val target = repository.observe().first().first()

        repository.markRead(id = target.id)

        assertEquals(1, repository.unreadCount.first())
        assertEquals(true, repository.observe().first().first { item -> item.id == target.id }.isRead)
    }

    @Test
    fun `чужое уведомление нельзя отметить`() = runTest {
        seed()
        val foreign = repository(userId = 2L).observe().first().single()

        repository(userId = 1L).markRead(id = NotificationId(value = foreign.id.value))

        assertEquals(1, repository(userId = 2L).unreadCount.first())
    }
}
