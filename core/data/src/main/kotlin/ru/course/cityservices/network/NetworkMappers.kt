package ru.course.cityservices.network

import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.dto.AuthDto
import ru.course.cityservices.network.dto.ServiceDto

// Преобразователи DTO → домен (раздел 7.4 документа этапа 3).
// Строки сервера переводятся в типы только здесь; неизвестное значение – нарушение договорённости (П10)

internal fun ServiceDto.toDomain(): CityService = CityService(
    id = ServiceId(value = id),
    title = title,
    description = description,
    category = category,
)

/**
 * Ответ на вход → сеанс или ошибка входа. username берётся из запроса: сервер его не возвращает
 */
internal fun AuthDto.toSession(username: String): Outcome<Session, LoginError> = when {
    success -> Outcome.Success(
        value = Session(userId = UserId(value = userId), username = username, displayName = displayName),
    )

    errorCode == AuthDto.INVALID_CREDENTIALS -> Outcome.Failure(error = LoginError.InvalidCredentials)
    errorCode == AuthDto.UNAVAILABLE -> Outcome.Failure(error = LoginError.ServerUnavailable)

    else -> Outcome.Failure(
        error = LoginError.Network(error = DataError.Contract(detail = "errorCode=$errorCode")),
    )
}

/**
 * Строка статуса с сервера → RequestStatus. Неизвестная строка – событие ContractViolation
 */
internal fun parseRequestStatus(raw: String): Outcome<RequestStatus, AnalyticsEvent.ContractViolation> {
    val status = RequestStatus.fromName(name = raw)

    return if (status != null) {
        Outcome.Success(value = status)
    } else {
        Outcome.Failure(error = AnalyticsEvent.ContractViolation(field = AnalyticsEvent.ContractViolation.STATUS_FIELD, value = raw))
    }
}
