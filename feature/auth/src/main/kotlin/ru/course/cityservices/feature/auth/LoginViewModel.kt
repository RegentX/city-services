package ru.course.cityservices.feature.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.usecase.LoginUseCase

/**
 * ViewModel экрана входа. Навигацию не вызывает: после успешного входа SessionManager
 * переходит в LoggedIn, и корень приложения показывает экраны сеанса (ADR-005)
 */
class LoginViewModel(private val login: LoginUseCase) : ViewModel() {

    private val mutableState = MutableStateFlow<LoginUiState>(value = LoginUiState.Editing())

    val state: StateFlow<LoginUiState> = mutableState.asStateFlow()

    fun onUsernameChange(text: String) = dispatch(event = LoginEvent.UsernameChanged(text = text))

    fun onPasswordChange(text: String) = dispatch(event = LoginEvent.PasswordChanged(text = text))

    fun onDemoAccess() = dispatch(event = LoginEvent.DemoAccessFilled)

    fun onSubmit() {
        val current = mutableState.value

        // Повторное нажатие во время запроса игнорируется
        if (!current.canSubmit) return

        dispatch(event = LoginEvent.SubmitStarted)

        viewModelScope.launch {
            val outcome = login(username = current.username, password = current.password)

            dispatch(event = LoginEvent.SubmitFinished(outcome = outcome))
        }
    }

    private fun dispatch(event: LoginEvent) {
        mutableState.update { state -> reduceLogin(state = state, event = event) }
    }
}
