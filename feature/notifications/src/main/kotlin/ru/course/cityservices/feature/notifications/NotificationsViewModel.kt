package ru.course.cityservices.feature.notifications

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.model.NotificationId

/**
 * ViewModel уведомлений. Список приходит потоком из NotificationRepository сеанса.
 * Отметка о прочтении пишется в хранилище, новое состояние приходит из того же потока (П7)
 */
class NotificationsViewModel(
    private val notifications: NotificationRepository,
) : ViewModel() {

    // Eagerly: ViewModel живёт не дольше сеанса, подписка отменяется вместе с ней
    val state: StateFlow<NotificationsUiState> =
        notifications.observe()
            .map(::notificationsUiState)
            .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = NotificationsUiState.Loading)

    fun onNotificationClick(id: NotificationId) {
        viewModelScope.launch { notifications.markRead(id = id) }
    }
}
