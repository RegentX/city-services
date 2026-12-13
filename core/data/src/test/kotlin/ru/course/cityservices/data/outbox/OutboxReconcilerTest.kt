package ru.course.cityservices.data.outbox

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.data.FakeRequestDao
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.RequestEntity

class OutboxReconcilerTest {

    private val dao = FakeRequestDao()
    private var scheduled = 0

    private fun reconciler(userId: Long) =
        OutboxReconciler(userId = UserId(value = userId), dao = dao, scheduler = { scheduled++ })

    private fun row(id: String, userId: Long, delivery: String) = RequestEntity(
        id = id,
        serverId = null,
        userId = userId,
        serviceId = 1L,
        comment = "Комментарий",
        address = "ул. Ленина, 12",
        createdAt = 1L,
        status = "CREATED",
        delivery = delivery,
        rejectReason = null,
    )

    @Test
    fun `ставит задачу, если у пользователя есть PENDING`() = runTest {
        dao.rows.value = listOf(row(id = "a", userId = 1L, delivery = "PENDING"))

        reconciler(userId = 1L).reconcile()

        assertEquals(1, scheduled)
    }

    @Test
    fun `не ставит задачу, если очередь пуста`() = runTest {
        reconciler(userId = 1L).reconcile()

        assertEquals(0, scheduled)
    }

    @Test
    fun `не ставит задачу для доставленных и отклонённых заявок`() = runTest {
        dao.rows.value = listOf(
            row(id = "a", userId = 1L, delivery = "DELIVERED"),
            row(id = "b", userId = 1L, delivery = "REJECTED"),
        )

        reconciler(userId = 1L).reconcile()

        assertEquals(0, scheduled)
    }

    @Test
    fun `не ставит задачу из-за PENDING другого пользователя`() = runTest {
        dao.rows.value = listOf(row(id = "a", userId = 2L, delivery = "PENDING"))

        reconciler(userId = 1L).reconcile()

        assertEquals(0, scheduled)
    }
}
