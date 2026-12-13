package ru.course.cityservices.network.dto

/** Тело запроса на создание заявки. clientRequestId – ключ идемпотентности (ADR-006). */
internal data class CreateRequestDto(
    val clientRequestId: String,
    val userId: Long,
    val serviceId: Long,
    val comment: String,
    val address: String,
)
