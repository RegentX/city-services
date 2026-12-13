package ru.course.cityservices.ui.text

import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.DeliveryState

/** Названия статусов заявки для пользователя (А10): бейджи, фильтры истории и текст уведомлений. */
object StatusTexts {

    fun title(status: RequestStatus): String = when (status) {
        RequestStatus.CREATED -> "Создана"
        RequestStatus.ACCEPTED -> "Принята"
        RequestStatus.IN_PROGRESS -> "В работе"
        RequestStatus.DONE -> "Выполнена"
    }

    /** Состояние доставки заявки до сервера. */
    fun delivery(state: DeliveryState): String = when (state) {
        DeliveryState.PENDING -> "Ожидает отправки"
        DeliveryState.DELIVERED -> "Отправлена"
        DeliveryState.REJECTED -> "Отклонена"
    }
}
