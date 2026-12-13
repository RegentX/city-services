package ru.course.cityservices.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.RequestEntity
import java.util.UUID
import kotlin.time.Clock
import kotlin.time.Instant

class RoomRequestRepositoryTest {

    private val dao = FakeRequestDao()
    private var scheduled = 0
    private val now = Instant.fromEpochMilliseconds(epochMilliseconds = 1_000L)
    private val clock = object : Clock {
        override fun now(): Instant = now
    }

    private fun repository(userId: Long) = RoomRequestRepository(
        userId = UserId(value = userId),
        dao = dao,
        scheduler = { scheduled++ },
        clock = clock,
    )

    private val draft = RequestDraft(serviceId = ServiceId(value = 1L), comment = "Снег не убран", address = "ул. Ленина, 12")

    private fun row(id: String, userId: Long, createdAt: Long) = RequestEntity(
        id = id,
        serverId = null,
        userId = userId,
        serviceId = 1L,
        comment = "Комментарий",
        address = "ул. Ленина, 12",
        createdAt = createdAt,
        status = "CREATED",
        delivery = "DELIVERED",
        rejectReason = null,
    )

    @Test
    fun `enqueue создаёт одну строку с UUID и PENDING и ставит отправку`() = runTest {
        val id = repository(userId = 1L).enqueue(draft = draft)

        val rows = dao.rows.value
        assertEquals(1, rows.size)
        assertEquals(id.value, rows.single().id)
        assertEquals(id.value, UUID.fromString(id.value).toString())
        assertEquals("PENDING", rows.single().delivery)
        assertEquals("CREATED", rows.single().status)
        assertNull(rows.single().serverId)
        assertEquals(1L, rows.single().userId)
        assertEquals(1_000L, rows.single().createdAt)
        assertEquals(1, scheduled)
    }

    @Test
    fun `каждая заявка получает свой ключ`() = runTest {
        val repository = repository(userId = 1L)

        val first = repository.enqueue(draft = draft)
        val second = repository.enqueue(draft = draft)

        assertEquals(2, setOf(first, second).size)
        assertEquals(2, dao.rows.value.size)
    }

    @Test
    fun `новая заявка видна в observeMine как PENDING`() = runTest {
        val repository = repository(userId = 1L)

        val id = repository.enqueue(draft = draft)

        val mine = repository.observeMine().first().single()
        assertEquals(id, mine.id)
        assertEquals(DeliveryState.PENDING, mine.delivery)
        assertEquals(RequestStatus.CREATED, mine.status)
    }

    @Test
    fun `observeMine отдаёт только заявки своего пользователя (П3)`() = runTest {
        dao.rows.value = listOf(
            row(id = "a", userId = 1L, createdAt = 1L),
            row(id = "b", userId = 2L, createdAt = 2L),
            row(id = "c", userId = 1L, createdAt = 3L),
        )

        val mine = repository(userId = 1L).observeMine().first()
        val other = repository(userId = 2L).observeMine().first()

        assertEquals(listOf(RequestId(value = "c"), RequestId(value = "a")), mine.map { request -> request.id })
        assertEquals(listOf(RequestId(value = "b")), other.map { request -> request.id })
    }

    @Test
    fun `заявка другого пользователя не попадает в мою историю`() = runTest {
        repository(userId = 2L).enqueue(draft = draft)

        assertEquals(emptyList<Any>(), repository(userId = 1L).observeMine().first())
    }
}
