package ru.course.cityservices.feature.requests

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestSync

/**
 * ViewModel истории заявок. Список приходит потоком из RequestRepository сеанса,
 * статусы обновляет RequestSync. При открытии экрана сервер опрашивается вне расписания
 */
class RequestsViewModel(
    requests: RequestRepository,
    private val sync: RequestSync,
) : ViewModel() {

    private val filter = MutableStateFlow(value = StatusFilter.ALL)

    // Eagerly: ViewModel живёт не дольше сеанса, подписки отменяются вместе с ней
    val state: StateFlow<RequestsUiState> =
        combine(requests.observeMine(), filter, sync.status, ::requestsUiState)
            .stateIn(scope = viewModelScope, started = SharingStarted.Eagerly, initialValue = RequestsUiState.Loading)

    init {
        sync.refreshNow()
    }

    fun onFilterSelect(value: StatusFilter) {
        filter.value = value
    }

    fun onRefresh() = sync.refreshNow()
}
