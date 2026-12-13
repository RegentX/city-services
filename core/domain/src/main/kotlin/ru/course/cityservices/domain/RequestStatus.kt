package ru.course.cityservices.domain

// Статус заявки (раздел 8.1). Остальные доменные модели – в пакете domain.model.
// Тексты статусов для пользователя выбирает :core:designsystem (StatusTexts)
enum class RequestStatus {
    CREATED,
    ACCEPTED,
    IN_PROGRESS,
    DONE,
    ;

    companion object {

        /** Имя перечисления (строка из базы или с сервера) → статус; неизвестная строка – null. */
        fun fromName(name: String): RequestStatus? = entries.firstOrNull { entry -> entry.name == name }
    }
}

/** Вид перехода статуса, который пришёл с сервера (ADR-007). */
enum class StatusTransition {
    /** Статус не изменился. */
    UNCHANGED,

    /** Вперёд на один шаг. */
    FORWARD,

    /** Вперёд через шаг: опрос пропустил промежуточный статус. */
    FORWARD_SKIPPED,

    /** Назад: нарушение договорённости с сервером. */
    BACKWARD,
}

/**
 * Правила жизни заявки: конечный статус и вид перехода, который пришёл с сервера
 */
object StatusRules {

    fun isTerminal(status: RequestStatus): Boolean = status == RequestStatus.DONE

    /**
     * Классифицирует переход по порядку статусов в цепочке CREATED → ... → DONE
     */
    fun classify(from: RequestStatus, to: RequestStatus): StatusTransition {
        val step = to.ordinal - from.ordinal

        return when {
            step == 0 -> StatusTransition.UNCHANGED
            step == 1 -> StatusTransition.FORWARD
            step > 1 -> StatusTransition.FORWARD_SKIPPED

            else -> StatusTransition.BACKWARD
        }
    }
}
