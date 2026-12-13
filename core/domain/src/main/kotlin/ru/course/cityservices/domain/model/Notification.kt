package ru.course.cityservices.domain.model

import ru.course.cityservices.domain.RequestStatus
import kotlin.time.Instant

/** Уведомление о смене статуса заявки. */
data class Notification(
    val id: NotificationId,
    val requestId: RequestId,
    val from: RequestStatus,
    val to: RequestStatus,
    val createdAt: Instant,
    val isRead: Boolean,
)
