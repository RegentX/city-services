package ru.course.cityservices.domain

/** Проверка формы заявки. Возвращает типы ошибок; тексты выбирает :core:designsystem (П4). */
object RequestValidator {

    const val MIN_COMMENT_LENGTH = 10

    fun validateComment(comment: String): ValidationError? = when {
        comment.isBlank() -> ValidationError.COMMENT_EMPTY
        // Пробелы по краям не считаются: "   яма     " – короткий комментарий
        comment.trim().length < MIN_COMMENT_LENGTH -> ValidationError.COMMENT_TOO_SHORT

        else -> null
    }

    fun validateAddress(address: String): ValidationError? = when {
        address.isBlank() -> ValidationError.ADDRESS_EMPTY

        else -> null
    }

    /**
     * Полная проверка: возвращает список всех ошибок сразу (комментарий и адрес)
     */
    fun validate(comment: String, address: String): List<ValidationError> =
        listOfNotNull(validateComment(comment = comment), validateAddress(address = address))
}
