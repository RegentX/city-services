package ru.course.cityservices.domain.model

import ru.course.cityservices.domain.RequestStatus
import kotlin.time.Instant

/** Заявка пользователя. Статус меняет сервер, доставку – очередь отправки. */
data class ServiceRequest(
    val id: RequestId,
    val serverId: ServerRequestId?,
    val serviceId: ServiceId,
    val comment: String,
    val address: String,
    val createdAt: Instant,
    val status: RequestStatus,
    val delivery: DeliveryState,
    val rejectReason: String?,
)

/** Данные формы новой заявки до постановки в очередь. */
data class RequestDraft(
    val serviceId: ServiceId,
    val comment: String,
    val address: String,
)
