package ru.course.cityservices.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServerRequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.domain.model.UserId
import kotlin.time.Instant

class StorageMappersTest {

    private val entity = RequestEntity(
        id = "server-100001",
        serverId = 100_001L,
        userId = 1L,
        serviceId = 3L,
        comment = "Яма у подъезда",
        address = "ул. Ленина, 12",
        createdAt = 1_700_000_000_000L,
        status = "IN_PROGRESS",
        delivery = "DELIVERED",
        rejectReason = null,
    )

    @Test
    fun `строка заявки переводится в доменную модель`() {
        assertEquals(
            ServiceRequest(
                id = RequestId(value = "server-100001"),
                serverId = ServerRequestId(value = 100_001L),
                serviceId = ServiceId(value = 3L),
                comment = "Яма у подъезда",
                address = "ул. Ленина, 12",
                createdAt = Instant.fromEpochMilliseconds(epochMilliseconds = 1_700_000_000_000L),
                status = RequestStatus.IN_PROGRESS,
                delivery = DeliveryState.DELIVERED,
                rejectReason = null,
            ),
            entity.toDomainOrNull(),
        )
    }

    @Test
    fun `отклонённая заявка без номера сервера сохраняет причину`() {
        val rejected = entity.copy(serverId = null, delivery = "REJECTED", rejectReason = "Адрес не найден")

        val domain = rejected.toDomainOrNull()

        assertNull(domain?.serverId)
        assertEquals(DeliveryState.REJECTED, domain?.delivery)
        assertEquals("Адрес не найден", domain?.rejectReason)
    }

    @Test
    fun `строка с неизвестным статусом или доставкой пропускается`() {
        assertNull(entity.copy(status = "Создана").toDomainOrNull())
        assertNull(entity.copy(delivery = "SENDING").toDomainOrNull())
    }

    @Test
    fun `черновик становится строкой очереди CREATED и PENDING`() {
        val draft = RequestDraft(serviceId = ServiceId(value = 2L), comment = "Фонарь не горит", address = "пр. Мира, 4")

        val created = draft.toPendingEntity(
            id = RequestId(value = "uuid-1"),
            userId = UserId(value = 2L),
            createdAt = Instant.fromEpochMilliseconds(epochMilliseconds = 42L),
        )

        assertEquals(
            RequestEntity(
                id = "uuid-1",
                serverId = null,
                userId = 2L,
                serviceId = 2L,
                comment = "Фонарь не горит",
                address = "пр. Мира, 4",
                createdAt = 42L,
                status = "CREATED",
                delivery = "PENDING",
                rejectReason = null,
            ),
            created,
        )
    }

    @Test
    fun `уведомление переводится в доменную модель`() {
        val row = NotificationEntity(
            id = 7L,
            userId = 1L,
            requestId = "server-100001",
            fromStatus = "ACCEPTED",
            toStatus = "IN_PROGRESS",
            createdAt = 5L,
            isRead = true,
        )

        assertEquals(
            Notification(
                id = NotificationId(value = 7L),
                requestId = RequestId(value = "server-100001"),
                from = RequestStatus.ACCEPTED,
                to = RequestStatus.IN_PROGRESS,
                createdAt = Instant.fromEpochMilliseconds(epochMilliseconds = 5L),
                isRead = true,
            ),
            row.toDomainOrNull(),
        )
    }

    @Test
    fun `уведомление с неизвестным статусом пропускается`() {
        val row = NotificationEntity(
            userId = 1L,
            requestId = "r",
            fromStatus = "CREATED",
            toStatus = "ARCHIVED",
            createdAt = 0L,
        )

        assertNull(row.toDomainOrNull())
    }
}
