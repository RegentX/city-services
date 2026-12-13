package ru.course.cityservices.network

import org.junit.Assert.assertEquals
import org.junit.Test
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

class NetworkMappersTest {

    @Test
    fun `услуга переводится в доменную модель`() {
        val dto = ServiceDto(id = 3L, title = "Освещение", description = "Фонари", category = "Дворы")

        assertEquals(
            CityService(id = ServiceId(value = 3L), title = "Освещение", description = "Фонари", category = "Дворы"),
            dto.toDomain(),
        )
    }

    @Test
    fun `успешный вход даёт сеанс с именем из запроса`() {
        val dto = AuthDto(success = true, userId = 2L, displayName = "Второй пользователь")

        assertEquals(
            Outcome.Success(
                value = Session(userId = UserId(value = 2L), username = "user2", displayName = "Второй пользователь"),
            ),
            dto.toSession(username = "user2"),
        )
    }

    @Test
    fun `код INVALID_CREDENTIALS даёт ошибку неверных данных`() {
        val dto = AuthDto(success = false, userId = -1L, displayName = "", errorCode = AuthDto.INVALID_CREDENTIALS)

        assertEquals(Outcome.Failure(error = LoginError.InvalidCredentials), dto.toSession(username = "RUT"))
    }

    @Test
    fun `код UNAVAILABLE даёт ошибку недоступного сервера`() {
        val dto = AuthDto(success = false, userId = -1L, displayName = "", errorCode = AuthDto.UNAVAILABLE)

        assertEquals(Outcome.Failure(error = LoginError.ServerUnavailable), dto.toSession(username = "RUT"))
    }

    @Test
    fun `неизвестный код ошибки входа – нарушение договорённости`() {
        val dto = AuthDto(success = false, userId = -1L, displayName = "", errorCode = "LOCKED")

        assertEquals(
            Outcome.Failure(error = LoginError.Network(error = DataError.Contract(detail = "errorCode=LOCKED"))),
            dto.toSession(username = "RUT"),
        )
    }

    @Test
    fun `известные строки статуса переводятся в RequestStatus`() {
        RequestStatus.entries.forEach { status ->
            assertEquals(Outcome.Success(value = status), parseRequestStatus(raw = status.name))
        }
    }

    @Test
    fun `неизвестная строка статуса даёт ContractViolation`() {
        assertEquals(
            Outcome.Failure(error = AnalyticsEvent.ContractViolation(field = "status", value = "Отменена")),
            parseRequestStatus(raw = "Отменена"),
        )
    }
}
