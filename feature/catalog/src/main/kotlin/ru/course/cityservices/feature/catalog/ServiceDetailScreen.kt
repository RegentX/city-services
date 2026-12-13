package ru.course.cityservices.feature.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.ui.component.CenteredBox
import ru.course.cityservices.ui.component.RetryMessage
import ru.course.cityservices.ui.text.ErrorTexts

/** Карточка услуги с формой заявки. Получает только состояние и обработчики (ADR-004). */
@Composable
fun ServiceDetailScreen(
    state: ServiceDetailUiState,
    onCommentChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit,
) {
    when (state) {
        is ServiceDetailUiState.Form -> ServiceForm(
            form = state,
            onCommentChange = onCommentChange,
            onAddressChange = onAddressChange,
            onSubmit = onSubmit,
            onBack = onBack,
        )

        ServiceDetailUiState.NotFound -> Message(onBack = onBack) {
            RetryMessage(text = ErrorTexts.SERVICE_NOT_FOUND, onRetry = onRetry)
        }

        is ServiceDetailUiState.LoadFailed -> Message(onBack = onBack) {
            RetryMessage(text = ErrorTexts.data(error = state.error), onRetry = onRetry)
        }

        // Queued виден один кадр до перехода к истории заявок
        ServiceDetailUiState.Loading, is ServiceDetailUiState.Queued -> Message(onBack = onBack) {
            CircularProgressIndicator()
        }
    }
}

@Composable
private fun ServiceForm(
    form: ServiceDetailUiState.Form,
    onCommentChange: (String) -> Unit,
    onAddressChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onBack: () -> Unit,
) {
    val service = form.service
    val sending = form.isSubmitting

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 20.dp),
    ) {
        Text(
            text = service.title,
            style = MaterialTheme.typography.headlineSmall,
        )
        Text(
            text = service.category,
            color = MaterialTheme.colorScheme.secondary,
            style = MaterialTheme.typography.labelMedium,
        )
        Spacer(modifier = Modifier.height(height = 8.dp))
        Text(text = service.description)
        Spacer(modifier = Modifier.height(height = 20.dp))
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = form.comment,
            onValueChange = onCommentChange,
            label = {
                Text(text = "Комментарий")
            },
            enabled = !sending,
            isError = form.commentErrors.isNotEmpty(),
            supportingText = fieldErrors(errors = form.commentErrors),
            minLines = 3,
        )
        Spacer(modifier = Modifier.height(height = 12.dp))
        OutlinedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = form.address,
            onValueChange = onAddressChange,
            label = {
                Text(text = "Адрес (улица, дом)")
            },
            enabled = !sending,
            isError = form.addressErrors.isNotEmpty(),
            supportingText = fieldErrors(errors = form.addressErrors),
            singleLine = true,
        )
        Spacer(modifier = Modifier.height(height = 12.dp))

        Row {
            OutlinedButton(
                onClick = onBack,
                enabled = !sending,
            ) {
                Text(text = "Назад")
            }
            Spacer(modifier = Modifier.width(width = 8.dp))
            Button(
                onClick = onSubmit,
                enabled = !sending,
            ) {
                Text(text = if (sending) "Отправка…" else "Создать заявку")
            }
        }
    }
}

// Текст ошибок под полем; null – у поля нет ошибок
private fun fieldErrors(errors: List<ValidationError>): (@Composable () -> Unit)? =
    if (errors.isEmpty()) {
        null
    } else {
        {
            Text(text = errors.joinToString(separator = "\n") { error -> ErrorTexts.validation(error = error) })
        }
    }

@Composable
private fun Message(onBack: () -> Unit, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 20.dp),
    ) {
        CenteredBox(content = content)
        OutlinedButton(onClick = onBack) {
            Text(text = "Назад")
        }
    }
}
