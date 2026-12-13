package ru.course.cityservices.domain.model

/** Путь заявки до сервера (раздел 8.2). Состояние «отправляется» не хранится. */
enum class DeliveryState {
    PENDING,
    DELIVERED,
    REJECTED,
    ;

    companion object {

        /** Имя перечисления из базы → состояние доставки; неизвестная строка – null. */
        fun fromName(name: String): DeliveryState? = entries.firstOrNull { entry -> entry.name == name }
    }
}
