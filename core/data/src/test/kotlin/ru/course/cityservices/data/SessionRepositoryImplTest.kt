package ru.course.cityservices.data

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.dto.AuthDto
import java.io.IOException

class SessionRepositoryImplTest {

    private val api = FakeCityApi()
    private val storage = FakeSessionStorage()
    private val analytics = FakeAnalytics()
    private val repository = SessionRepositoryImpl(api = api, storage = storage, analytics = analytics)

    private val session = Session(userId = UserId(value = 2L), username = "user2", displayName = "Второй пользователь")

    @Test
    fun `успешный вход сохраняет сеанс`() = runTest {
        api.loginResult = { AuthDto(success = true, userId = 2L, displayName = "Второй пользователь") }

        val outcome = repository.login(username = "user2", password = "user2")

        assertEquals(Outcome.Success(value = session), outcome)
        assertEquals(session, repository.session.first())
        assertEquals(listOf(AnalyticsEvent.LoginSucceeded(userId = UserId(value = 2L))), analytics.events)
    }

    @Test
    fun `неверный пароль не сохраняет сеанс`() = runTest {
        api.loginResult = { AuthDto(success = false, userId = -1L, displayName = "", errorCode = AuthDto.INVALID_CREDENTIALS) }

        val outcome = repository.login(username = "user2", password = "wrong")

        assertEquals(Outcome.Failure(error = LoginError.InvalidCredentials), outcome)
        assertNull(repository.session.first())
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.LoginFailed), analytics.events)
    }

    @Test
    fun `сервер недоступен`() = runTest {
        api.loginResult = { AuthDto(success = false, userId = -1L, displayName = "", errorCode = AuthDto.UNAVAILABLE) }

        assertEquals(
            Outcome.Failure(error = LoginError.ServerUnavailable),
            repository.login(username = "user2", password = "user2"),
        )
        assertNull(storage.session.value)
    }

    @Test
    fun `ошибка записи сеанса - ошибка Network, а не падение`() = runTest {
        api.loginResult = { AuthDto(success = true, userId = 2L, displayName = "Второй пользователь") }
        storage.saveError = IOException("диск заполнен")

        val outcome = repository.login(username = "user2", password = "user2")

        assertEquals(Outcome.Failure(error = LoginError.Network(error = DataError.Offline)), outcome)
        assertNull(storage.session.value)
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.LoginFailed), analytics.events)
    }

    @Test
    fun `сбой сети даёт ошибку Network`() = runTest {
        api.loginResult = { throw IOException("Сеть недоступна") }

        assertEquals(
            Outcome.Failure(error = LoginError.Network(error = DataError.Offline)),
            repository.login(username = "user2", password = "user2"),
        )
        assertNull(storage.session.value)
        assertEquals(listOf<AnalyticsEvent>(AnalyticsEvent.LoginFailed), analytics.events)
    }

    @Test
    fun `сохранённый сеанс восстанавливается`() = runTest {
        val restored = SessionRepositoryImpl(api = api, storage = FakeSessionStorage(initial = session), analytics = analytics)

        assertEquals(session, restored.session.first())
    }

    @Test
    fun `выход очищает сеанс`() = runTest {
        repository.login(username = "RUT", password = "RUT")

        repository.logout()

        assertNull(repository.session.first())
    }
}
