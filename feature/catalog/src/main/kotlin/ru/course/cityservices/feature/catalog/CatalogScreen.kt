package ru.course.cityservices.feature.catalog

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.ui.component.CenteredBox
import ru.course.cityservices.ui.component.RetryMessage
import ru.course.cityservices.ui.text.ErrorTexts

/** Экран каталога. Получает только состояние и обработчики (ADR-004). */
@Composable
fun CatalogScreen(
    state: CatalogUiState,
    onOpenService: (CityService) -> Unit,
    onOpenRequests: () -> Unit,
    onOpenNotifications: () -> Unit,
    onRetry: () -> Unit,
    onLogout: () -> Unit,
) {
    val header = state.header()
    val unread = header?.unreadCount ?: 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(weight = 1f)) {
                Text(
                    text = if (header != null) "Здравствуйте, ${header.displayName}" else "Здравствуйте",
                    style = MaterialTheme.typography.headlineSmall,
                )
                Text(
                    text = "Каталог городских услуг",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            TextButton(onClick = onLogout) {
                Text(text = "Выйти")
            }
        }

        Spacer(modifier = Modifier.height(height = 12.dp))
        Row {
            Button(
                modifier = Modifier.weight(weight = 1f),
                onClick = onOpenRequests,
            ) {
                Text(text = "Мои заявки")
            }
            Spacer(modifier = Modifier.width(width = 8.dp))
            Button(
                modifier = Modifier.weight(weight = 1f),
                onClick = onOpenNotifications,
            ) {
                Text(text = if (unread > 0) "Уведомления ($unread)" else "Уведомления")
            }
        }

        header?.error?.let { error ->
            Spacer(modifier = Modifier.height(height = 8.dp))
            Text(
                text = ErrorTexts.data(error = error),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(modifier = Modifier.height(height = 12.dp))

        when (state) {
            CatalogUiState.Loading -> CenteredBox {
                CircularProgressIndicator()
            }

            is CatalogUiState.Failed -> CenteredBox {
                RetryMessage(
                    text = ErrorTexts.data(error = state.error),
                    onRetry = onRetry,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            is CatalogUiState.Empty -> CenteredBox {
                Text(text = "Каталог пуст")
            }

            is CatalogUiState.Content -> LazyColumn(modifier = Modifier.weight(weight = 1f)) {
                // Ключ – номер услуги: Compose узнаёт те же элементы после обновления каталога (П8)
                items(items = state.services, key = { service -> service.id.value }) { service ->
                    ServiceCard(
                        modifier = Modifier.padding(vertical = 6.dp),
                        service = service,
                        onOpen = onOpenService,
                    )
                }
            }
        }
    }
}

// Шапка экрана: имя, счётчик уведомлений и ошибка обновления. До загрузки каталога её данных нет
private data class CatalogHeader(val displayName: String, val unreadCount: Int, val error: DataError?)

private fun CatalogUiState.header(): CatalogHeader? = when (this) {
    is CatalogUiState.Content -> CatalogHeader(displayName = displayName, unreadCount = unreadCount, error = error)
    is CatalogUiState.Empty -> CatalogHeader(displayName = displayName, unreadCount = unreadCount, error = error)
    CatalogUiState.Loading, is CatalogUiState.Failed -> null
}
