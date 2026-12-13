package ru.course.cityservices.network.dto

/** Ответ сервера на вход. При отказе сервер присылает код ошибки, а не готовый текст. */
internal data class AuthDto(
    val success: Boolean,
    val userId: Long,
    val displayName: String,
    val errorCode: String? = null,
) {

    companion object {

        const val INVALID_CREDENTIALS = "INVALID_CREDENTIALS"

        const val UNAVAILABLE = "UNAVAILABLE"
    }
}
