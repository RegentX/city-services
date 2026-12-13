package ru.course.cityservices.network.dto

/** Ошибки, которые сервер возвращает осознанно. Сетевые сбои – IOException. */
internal sealed class ApiError(message: String) : Exception(message) {

    /** Сервер отклонил заявку (аналог HTTP 422). Повтор с теми же данными не поможет. */
    class Rejected(val reason: String) : ApiError(message = reason)
}
