package ru.course.cityservices.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.domain.FakeSessions
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId

class LoginUseCaseTest {

    private val session = Session(userId = UserId(value = 1), username = "demo", displayName = "Демо")

    @Test
    fun `пустые поля не доходят до хранилища`() = runTest {
        val sessions = FakeSessions(result = Outcome.Success(value = session))
        val login = LoginUseCase(sessions = sessions)

        assertEquals(Outcome.Failure(error = LoginError.EmptyFields), login(username = "", password = "demo"))
        assertEquals(Outcome.Failure(error = LoginError.EmptyFields), login(username = "demo", password = "  "))
        assertEquals(emptyList<Pair<String, String>>(), sessions.loginCalls)
    }

    @Test
    fun `успешный вход возвращает сеанс`() = runTest {
        val sessions = FakeSessions(result = Outcome.Success(value = session))

        val result = LoginUseCase(sessions = sessions)(username = "demo", password = "demo")

        assertEquals(Outcome.Success(value = session), result)
        assertEquals(listOf("demo" to "demo"), sessions.loginCalls)
        assertEquals(session, sessions.session.value)
    }

    @Test
    fun `неверный пароль передаётся как есть`() = runTest {
        val sessions = FakeSessions(result = Outcome.Failure(error = LoginError.InvalidCredentials))

        val result = LoginUseCase(sessions = sessions)(username = "demo", password = "wrong")

        assertEquals(Outcome.Failure(error = LoginError.InvalidCredentials), result)
    }

    @Test
    fun `недоступный сервер передаётся как есть`() = runTest {
        val sessions = FakeSessions(result = Outcome.Failure(error = LoginError.ServerUnavailable))

        val result = LoginUseCase(sessions = sessions)(username = "demo", password = "demo")

        assertEquals(Outcome.Failure(error = LoginError.ServerUnavailable), result)
    }
}
