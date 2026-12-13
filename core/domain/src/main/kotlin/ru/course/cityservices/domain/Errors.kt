package ru.course.cityservices.domain

// Типы ошибок. Тексты для пользователя выбирает :core:designsystem (ErrorTexts)

sealed interface DataError {

    data object Offline : DataError

    data object Timeout : DataError

    data class Contract(val detail: String) : DataError
}

sealed interface LoginError {

    data object EmptyFields : LoginError

    data object InvalidCredentials : LoginError

    data object ServerUnavailable : LoginError

    data class Network(val error: DataError) : LoginError
}

enum class ValidationError {
    COMMENT_EMPTY,
    COMMENT_TOO_SHORT,
    ADDRESS_EMPTY,
}
