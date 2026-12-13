package ru.course.cityservices.domain.model

/** Городская услуга из каталога. */
data class CityService(
    val id: ServiceId,
    val title: String,
    val description: String,
    val category: String,
)
