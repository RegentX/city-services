package ru.course.cityservices.feature.auth

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import ru.course.cityservices.ui.text.ErrorTexts

/** Экран входа. Получает только состояние и обработчики (ADR-004). */
@Composable
fun LoginScreen(
    state: LoginUiState,
    onUsernameChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onDemoAccess: () -> Unit,
) {
    val submitting = state is LoginUiState.Submitting
    val error = (state as? LoginUiState.Editing)?.error

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Городские услуги",
            style = MaterialTheme.typography.headlineMedium,
        )
        Text(
            text = "Личный кабинет жителя",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(height = 24.dp))
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.username,
            onValueChange = onUsernameChange,
            label = {
                Text(text = "Имя пользователя")
            },
            enabled = !submitting,
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(height = 8.dp))
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = state.password,
            onValueChange = onPasswordChange,
            label = {
                Text(text = "Пароль")
            },
            enabled = !submitting,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(height = 16.dp))
        Button(
            modifier = Modifier.fillMaxWidth(),
            onClick = onSubmit,
            enabled = state.canSubmit,
        ) {
            if (submitting) {
                CircularProgressIndicator(
                    modifier = Modifier.size(size = 18.dp),
                    strokeWidth = 2.dp,
                )
                Spacer(modifier = Modifier.width(width = 8.dp))
            }
            Text(text = if (submitting) "Выполняется вход…" else "Войти")
        }

        error?.let { loginError ->
            Spacer(modifier = Modifier.height(height = 8.dp))
            Text(
                text = ErrorTexts.login(error = loginError),
                color = MaterialTheme.colorScheme.error,
            )
        }

        Spacer(modifier = Modifier.height(height = 24.dp))
        OutlinedButton(
            modifier = Modifier.fillMaxWidth(),
            onClick = onDemoAccess,
            enabled = !submitting,
        ) {
            Text(text = "Заполнить демо-доступ")
        }
        Spacer(modifier = Modifier.height(height = 8.dp))
        Text(
            text = "Демо-доступ: $DEMO_USERNAME / $DEMO_PASSWORD",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
