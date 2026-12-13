package ru.course.cityservices.data.sync

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.storage.RequestEntity
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PollingPolicyTest {

    private val policy = PollingPolicy()

    private fun entity(status: String, delivery: String = "DELIVERED") = RequestEntity(
        id = "a",
        serverId = null,
        userId = 1L,
        serviceId = 1L,
        comment = "",
        address = "",
        createdAt = 0L,
        status = status,
        delivery = delivery,
        rejectReason = null,
    )

    @Test
    fun `опрос только при видимом приложении и активных заявках`() {
        assertTrue(policy.shouldPoll(isAppVisible = true, hasActiveRequests = true))
        assertFalse(policy.shouldPoll(isAppVisible = false, hasActiveRequests = true))
        assertFalse(policy.shouldPoll(isAppVisible = true, hasActiveRequests = false))
    }

    @Test
    fun `пауза 30 секунд, удвоение при ошибке до 5 минут`() {
        assertEquals(
            listOf(30.seconds, 60.seconds, 120.seconds, 240.seconds, 5.minutes, 5.minutes),
            (0..5).map { failures -> policy.pauseAfter(failures = failures) },
        )
    }

    @Test
    fun `активные заявки - CREATED, ACCEPTED, IN_PROGRESS, кроме отклонённых`() {
        assertTrue(entity(status = "CREATED", delivery = "PENDING").isAwaitingStatus())
        assertTrue(entity(status = "ACCEPTED").isAwaitingStatus())
        assertTrue(entity(status = "IN_PROGRESS").isAwaitingStatus())
        assertFalse(entity(status = "DONE").isAwaitingStatus())
        assertFalse(entity(status = "CREATED", delivery = "REJECTED").isAwaitingStatus())
        assertFalse(entity(status = "UNKNOWN").isAwaitingStatus())
    }
}
