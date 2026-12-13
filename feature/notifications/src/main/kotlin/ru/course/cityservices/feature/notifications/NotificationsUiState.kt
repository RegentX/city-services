package ru.course.cityservices.feature.notifications

import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.Notification
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.ui.text.StatusTexts
import kotlin.time.Instant

/** Состояние экрана уведомлений (раздел 8.4, ADR-004). */
sealed interface NotificationsUiState {

    data object Loading : NotificationsUiState

    data object Empty : NotificationsUiState

    data class Content(val items: List<NotificationItem>) : NotificationsUiState
}

/** Строка списка уведомлений. Хранит статусы, а не текст: текст собирает интерфейс (ADR-007). */
data class NotificationItem(
    val id: NotificationId,
    val from: RequestStatus,
    val to: RequestStatus,
    val createdAt: Instant,
    val isRead: Boolean,
)

/**
 * Чистая функция состояния экрана уведомлений. notifications = null – хранилище ещё не отдало список.
 * Порядок (новые сверху) задаёт хранилище
 */
internal fun notificationsUiState(notifications: List<Notification>?): NotificationsUiState = when {
    notifications == null -> NotificationsUiState.Loading
    notifications.isEmpty() -> NotificationsUiState.Empty
    else -> NotificationsUiState.Content(items = notifications.map { notification -> notification.toItem() })
}

/** Текст уведомления из пары статусов (ADR-007). Названия статусов – те же, что у StatusBadge. */
internal fun NotificationItem.text(): String =
    "Статус заявки: ${StatusTexts.title(status = from)} → ${StatusTexts.title(status = to)}"

private fun Notification.toItem(): NotificationItem = NotificationItem(
    id = id,
    from = from,
    to = to,
    createdAt = createdAt,
    isRead = isRead,
)
