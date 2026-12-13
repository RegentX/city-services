package ru.course.cityservices.feature.auth

import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.Session

/** Состояние экрана входа (раздел 8.4). */
sealed interface LoginUiState {

    val username: String

    val password: String

    data class Editing(
        override val username: String = "",
        override val password: String = "",
        val error: LoginError? = null,
    ) : LoginUiState

    /** Запрос входа выполняется. Поля хранятся, чтобы вернуть их в форму после ошибки. */
    data class Submitting(
        override val username: String,
        override val password: String,
    ) : LoginUiState
}

/** Кнопка «Войти» доступна только в режиме редактирования. */
val LoginUiState.canSubmit: Boolean
    get() = this is LoginUiState.Editing

/** События экрана входа. */
sealed interface LoginEvent {

    data class UsernameChanged(val text: String) : LoginEvent

    data class PasswordChanged(val text: String) : LoginEvent

    data object DemoAccessFilled : LoginEvent

    data object SubmitStarted : LoginEvent

    data class SubmitFinished(val outcome: Outcome<Session, LoginError>) : LoginEvent
}

// Демо-доступ совпадает с пользователем "RUT" в FakeApi (:core:data). Если он меняется там, менять и здесь
internal const val DEMO_USERNAME = "RUT"
internal const val DEMO_PASSWORD = "RUT"

/** Чистая функция состояния экрана входа: новое состояние по текущему и событию. */
internal fun reduceLogin(state: LoginUiState, event: LoginEvent): LoginUiState = when (state) {
    is LoginUiState.Editing -> when (event) {
        is LoginEvent.UsernameChanged -> state.copy(username = event.text, error = null)
        is LoginEvent.PasswordChanged -> state.copy(password = event.text, error = null)
        LoginEvent.DemoAccessFilled -> LoginUiState.Editing(username = DEMO_USERNAME, password = DEMO_PASSWORD)
        LoginEvent.SubmitStarted -> LoginUiState.Submitting(username = state.username, password = state.password)
        // Результат без запроса не приходит: состояние не меняется
        is LoginEvent.SubmitFinished -> state
    }

    is LoginUiState.Submitting -> when (event) {
        // После успеха экраны сеанса показывает корень по SessionState. Пароль в форме не остаётся
        is LoginEvent.SubmitFinished -> when (val outcome = event.outcome) {
            is Outcome.Success -> LoginUiState.Editing(username = state.username)
            is Outcome.Failure -> LoginUiState.Editing(
                username = state.username,
                password = state.password,
                error = outcome.error,
            )
        }

        // Во время запроса форма не меняется
        else -> state
    }
}
