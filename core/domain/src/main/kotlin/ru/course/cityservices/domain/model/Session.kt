package ru.course.cityservices.domain.model

/** Сеанс вошедшего пользователя. */
data class Session(
    val userId: UserId,
    val username: String,
    val displayName: String,
)
