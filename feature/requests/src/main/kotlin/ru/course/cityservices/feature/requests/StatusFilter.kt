package ru.course.cityservices.feature.requests

import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.ui.text.StatusTexts

/**
 * Фильтр истории заявок: все заявки или заявки одного статуса.
 * Отклонённая сервером заявка остаётся в статусе CREATED, но сервер её не принял:
 * она видна только в фильтре «Все»
 */
enum class StatusFilter(val status: RequestStatus?) {
    ALL(status = null),

    CREATED(status = RequestStatus.CREATED),

    ACCEPTED(status = RequestStatus.ACCEPTED),

    IN_PROGRESS(status = RequestStatus.IN_PROGRESS),

    DONE(status = RequestStatus.DONE),
    ;

    val title: String
        get() = status?.let(StatusTexts::title) ?: "Все"

    fun matches(request: ServiceRequest): Boolean =
        status == null || (request.delivery != DeliveryState.REJECTED && request.status == status)
}
