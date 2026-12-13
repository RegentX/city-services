package ru.course.cityservices.feature.requests

import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServerRequestId
import ru.course.cityservices.domain.model.ServiceRequest
import kotlin.time.Instant

/** Состояние экрана истории заявок (раздел 8.4, ADR-004). */
sealed interface RequestsUiState {

    data object Loading : RequestsUiState

    /** Под фильтр не попала ни одна заявка. */
    data class Empty(val filter: StatusFilter, val syncError: DataError?) : RequestsUiState

    data class Content(
        val items: List<RequestItem>,
        val filter: StatusFilter,
        val isRefreshing: Boolean,
        val syncError: DataError?,
    ) : RequestsUiState
}

/** Строка списка заявок. rejectReason есть только у заявки, которую отклонил сервер. */
data class RequestItem(
    val id: RequestId,
    val serverId: ServerRequestId?,
    val comment: String,
    val address: String,
    val createdAt: Instant,
    val status: RequestStatus,
    val delivery: DeliveryState,
    val rejectReason: String?,
)

// Список фильтров создаётся один раз, а не при каждом расчёте состояния (ADR-004, правило 6).
// Он не меняется, поэтому экран берёт его отсюда, а не из состояния
internal val allFilters: List<StatusFilter> = StatusFilter.entries.toList()

/**
 * Чистая функция состояния экрана заявок. Фильтрация и сортировка (новые сверху) – здесь,
 * а не в композиции (П9). requests = null – хранилище ещё не отдало список
 */
internal fun requestsUiState(
    requests: List<ServiceRequest>?,
    filter: StatusFilter,
    sync: SyncStatus,
): RequestsUiState {
    if (requests == null) return RequestsUiState.Loading

    val syncError = (sync as? SyncStatus.Failed)?.error
    val items = requests
        .filter { request -> filter.matches(request = request) }
        .sortedByDescending { request -> request.createdAt }
        .map { request -> request.toItem() }

    return if (items.isEmpty()) {
        RequestsUiState.Empty(filter = filter, syncError = syncError)
    } else {
        RequestsUiState.Content(
            items = items,
            filter = filter,
            isRefreshing = sync == SyncStatus.Running,
            syncError = syncError,
        )
    }
}

private fun ServiceRequest.toItem(): RequestItem = RequestItem(
    id = id,
    serverId = serverId,
    comment = comment,
    address = address,
    createdAt = createdAt,
    status = status,
    delivery = delivery,
    rejectReason = rejectReason.takeIf { delivery == DeliveryState.REJECTED },
)
