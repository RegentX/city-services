package ru.course.cityservices.feature.auth

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.domain.usecase.LoginUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class LoginViewModelTest {

    private lateinit var dispatcher: TestDispatcher

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher = dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `empty fields give EmptyFields error without server call`() = runTest(context = dispatcher) {
        val sessions = FakeSessions()
        val viewModel = LoginViewModel(login = LoginUseCase(sessions = sessions))

        viewModel.onUsernameChange(text = "RUT")
        viewModel.onSubmit()
        runCurrent()

        assertEquals(
            LoginUiState.Editing(username = "RUT", password = "", error = LoginError.EmptyFields),
            viewModel.state.value,
        )
        assertEquals(0, sessions.calls)
    }

    @Test
    fun `wrong password returns to editing with InvalidCredentials`() = runTest(context = dispatcher) {
        val sessions = FakeSessions(result = Outcome.Failure(error = LoginError.InvalidCredentials))
        val viewModel = filledViewModel(sessions = sessions, password = "wrong")

        viewModel.onSubmit()
        runCurrent()

        assertEquals(
            LoginUiState.Editing(username = "RUT", password = "wrong", error = LoginError.InvalidCredentials),
            viewModel.state.value,
        )
    }

    @Test
    fun `server unavailable returns to editing with ServerUnavailable`() = runTest(context = dispatcher) {
        val sessions = FakeSessions(result = Outcome.Failure(error = LoginError.ServerUnavailable))
        val viewModel = filledViewModel(sessions = sessions)

        viewModel.onSubmit()
        runCurrent()

        val state = viewModel.state.value as LoginUiState.Editing
        assertEquals(LoginError.ServerUnavailable, state.error)
        assertTrue(state.canSubmit)
    }

    @Test
    fun `network error is kept as typed error`() = runTest(context = dispatcher) {
        val error = LoginError.Network(error = DataError.Offline)
        val viewModel = filledViewModel(sessions = FakeSessions(result = Outcome.Failure(error = error)))

        viewModel.onSubmit()
        runCurrent()

        assertEquals(error, (viewModel.state.value as LoginUiState.Editing).error)
    }

    @Test
    fun `successful login calls repository and clears password`() = runTest(context = dispatcher) {
        val sessions = FakeSessions(result = Outcome.Success(value = SESSION))
        val viewModel = filledViewModel(sessions = sessions)

        viewModel.onSubmit()
        runCurrent()

        assertEquals(1, sessions.calls)
        assertEquals("RUT" to "RUT", sessions.lastCredentials)
        // Навигацию ViewModel не вызывает: экран меняет SessionState после записи сеанса
        assertEquals(LoginUiState.Editing(username = "RUT"), viewModel.state.value)
    }

    @Test
    fun `button is disabled while Submitting and repeated submit is ignored`() = runTest(context = dispatcher) {
        val gate = CompletableDeferred<Outcome<Session, LoginError>>()
        val sessions = FakeSessions(gate = gate)
        val viewModel = filledViewModel(sessions = sessions)

        viewModel.onSubmit()
        runCurrent()

        val state = viewModel.state.value
        assertEquals(LoginUiState.Submitting(username = "RUT", password = "RUT"), state)
        assertFalse(state.canSubmit)

        viewModel.onSubmit()
        viewModel.onUsernameChange(text = "other")
        runCurrent()

        assertEquals(1, sessions.calls)
        assertEquals(state, viewModel.state.value)

        gate.complete(value = Outcome.Success(value = SESSION))
        runCurrent()

        assertTrue(viewModel.state.value.canSubmit)
    }

    @Test
    fun `demo access fills demo credentials`() {
        val state = reduceLogin(
            state = LoginUiState.Editing(username = "x", error = LoginError.InvalidCredentials),
            event = LoginEvent.DemoAccessFilled,
        )

        assertEquals(LoginUiState.Editing(username = DEMO_USERNAME, password = DEMO_PASSWORD), state)
    }

    @Test
    fun `editing a field clears the previous error`() {
        val state = reduceLogin(
            state = LoginUiState.Editing(username = "RUT", password = "x", error = LoginError.InvalidCredentials),
            event = LoginEvent.PasswordChanged(text = "xy"),
        )

        assertEquals(LoginUiState.Editing(username = "RUT", password = "xy"), state)
    }

    private fun filledViewModel(sessions: FakeSessions, password: String = "RUT"): LoginViewModel =
        LoginViewModel(login = LoginUseCase(sessions = sessions)).apply {
            onUsernameChange(text = "RUT")
            onPasswordChange(text = password)
        }

    private class FakeSessions(
        private val result: Outcome<Session, LoginError> = Outcome.Success(value = SESSION),
        private val gate: CompletableDeferred<Outcome<Session, LoginError>>? = null,
    ) : SessionRepository {

        var calls = 0
            private set

        var lastCredentials: Pair<String, String>? = null
            private set

        override val session: Flow<Session?> = MutableStateFlow(value = null)

        override suspend fun login(username: String, password: String): Outcome<Session, LoginError> {
            calls++
            lastCredentials = username to password

            return gate?.await() ?: result
        }

        override suspend fun logout() = Unit
    }

    private companion object {
        val SESSION = Session(userId = UserId(value = 1L), username = "RUT", displayName = "RUT MIIT")
    }
}
