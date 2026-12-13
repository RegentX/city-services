package ru.course.cityservices.network.dto

/** Услуга из каталога в том виде, в котором её присылает сервер. */
internal data class ServiceDto(
    val id: Long,
    val title: String,
    val description: String,
    val category: String,
)
