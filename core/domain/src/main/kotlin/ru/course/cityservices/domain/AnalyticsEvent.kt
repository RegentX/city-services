package ru.course.cityservices.domain

import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.UserId

/** События аналитики. Типы вместо строк: опечатка в имени события не скомпилируется. */
sealed interface AnalyticsEvent {

    data class LoginSucceeded(val userId: UserId) : AnalyticsEvent

    data object LoginFailed : AnalyticsEvent

    data class ServiceOpened(val id: ServiceId) : AnalyticsEvent

    data class RequestQueued(val id: RequestId) : AnalyticsEvent

    data class RequestDelivered(val id: RequestId) : AnalyticsEvent

    data class RequestRejected(val id: RequestId) : AnalyticsEvent

    data class StatusChanged(val id: RequestId, val to: RequestStatus) : AnalyticsEvent

    data class ContractViolation(val field: String, val value: String) : AnalyticsEvent {

        companion object {

            /** Поле статуса заявки: неизвестная строка или шаг назад. */
            const val STATUS_FIELD = "status"
        }
    }

    /** Непредвиденное исключение в фоновой работе сеанса: работа продолжается, ошибка уходит в журнал. */
    data class UnexpectedError(val source: ErrorSource, val reason: String) : AnalyticsEvent
}

/** Где возникло непредвиденное исключение (AnalyticsEvent.UnexpectedError). */
enum class ErrorSource {
    /** Задача в scope сеанса (CoroutineExceptionHandler UserGraph). */
    SESSION,

    /** Источник обновлений статусов: опрос перезапускается после паузы. */
    SYNC_UPDATES,

    /** Применение ответа сервера: этот ответ пропускается. */
    SYNC_APPLY,
}

/** Аналитика. Реализация для устройства – LogcatAnalytics в :core:data, в тестах – фейк (П12). */
interface Analytics {

    fun track(event: AnalyticsEvent)
}
