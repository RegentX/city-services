package ru.course.cityservices.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.ServiceId

/**
 * ViewModel каталога. Живёт в ViewModelStore сеанса: после выхода UserGraph.close() её удаляет.
 * Выход меняет SessionState, и корень сам показывает экран входа (раздел 9.1).
 * Имя пользователя приходит из сеанса UserGraph: оно не меняется, пока граф жив
 */
class CatalogViewModel(
    private val displayName: String,
    private val catalog: CatalogRepository,
    notifications: NotificationRepository,
    private val sessions: SessionRepository,
    private val analytics: Analytics,
) : ViewModel() {

    private val refreshError = MutableStateFlow<DataError?>(value = null)

    // Eagerly: ViewModel живёт не дольше сеанса, подписки отменяются вместе с ней
    val state: StateFlow<CatalogUiState> = combine(
        catalog.state,
        notifications.unreadCount,
        refreshError,
    ) { catalogState, unread, error ->
        catalogUiState(displayName = displayName, catalog = catalogState, unreadCount = unread, refreshError = error)
    }.stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = CatalogUiState.Loading)

    init {
        refresh()
    }

    fun onRetry() = refresh()

    /** Событие аналитики отправляет ViewModel, а не клик в интерфейсе. */
    fun onServiceOpen(id: ServiceId) {
        analytics.track(event = AnalyticsEvent.ServiceOpened(id = id))
    }

    fun onLogout() {
        viewModelScope.launch { sessions.logout() }
    }

    private fun refresh() {
        viewModelScope.launch {
            val outcome = catalog.refresh()

            refreshError.value = (outcome as? Outcome.Failure)?.error
        }
    }
}
