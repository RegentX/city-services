package ru.course.cityservices.network.dto

/**
 * Заявка в том виде, в котором её присылает сервер.
 * Статус – строка (CREATED, ACCEPTED, IN_PROGRESS, DONE): сервер может прислать и неизвестное значение.
 * clientRequestId есть только у заявок, созданных приложением; у демо-заявок он null.
 */
internal data class RequestDto(
    val id: Long,
    val clientRequestId: String?,
    val userId: Long,
    val serviceId: Long,
    val status: String,
    val comment: String,
    val address: String,
    val createdAt: Long,
)
