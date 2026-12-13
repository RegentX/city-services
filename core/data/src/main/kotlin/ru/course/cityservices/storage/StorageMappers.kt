package ru.course.cityservices.storage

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

// Преобразователи сущность ↔ домен (раздел 7.4 документа этапа 3).
// Строки статуса и доставки переводятся в перечисления, числа – в типы идентификаторов.
// Строку с незнакомым значением читатель пропускает (null): в базу такие значения пишет только ошибка

internal fun RequestEntity.toDomainOrNull(): ServiceRequest? {
    val status = RequestStatus.fromName(name = status) ?: return null
    val delivery = DeliveryState.fromName(name = delivery) ?: return null

    return ServiceRequest(
        id = RequestId(value = id),
        serverId = serverId?.let { value -> ServerRequestId(value = value) },
        serviceId = ServiceId(value = serviceId),
        comment = comment,
        address = address,
        createdAt = Instant.fromEpochMilliseconds(epochMilliseconds = createdAt),
        status = status,
        delivery = delivery,
        rejectReason = rejectReason,
    )
}

/**
 * Черновик → новая строка очереди: status = CREATED, delivery = PENDING, serverId ещё нет
 */
internal fun RequestDraft.toPendingEntity(id: RequestId, userId: UserId, createdAt: Instant): RequestEntity = RequestEntity(
    id = id.value,
    serverId = null,
    userId = userId.value,
    serviceId = serviceId.value,
    comment = comment,
    address = address,
    createdAt = createdAt.toEpochMilliseconds(),
    status = RequestStatus.CREATED.name,
    delivery = DeliveryState.PENDING.name,
    rejectReason = null,
)

internal fun NotificationEntity.toDomainOrNull(): Notification? {
    val from = RequestStatus.fromName(name = fromStatus) ?: return null
    val to = RequestStatus.fromName(name = toStatus) ?: return null

    return Notification(
        id = NotificationId(value = id),
        requestId = RequestId(value = requestId),
        from = from,
        to = to,
        createdAt = Instant.fromEpochMilliseconds(epochMilliseconds = createdAt),
        isRead = isRead,
    )
}
