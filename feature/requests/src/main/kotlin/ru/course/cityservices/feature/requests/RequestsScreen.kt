package ru.course.cityservices.feature.requests

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.ui.component.CenteredBox
import ru.course.cityservices.ui.component.DeliveryBadge
import ru.course.cityservices.ui.component.StatusBadge
import ru.course.cityservices.ui.text.ErrorTexts
import ru.course.cityservices.util.TimeFormat

/** Экран истории заявок. Получает только состояние и обработчики (ADR-004). */
@Composable
fun RequestsScreen(
    state: RequestsUiState,
    onFilterSelect: (StatusFilter) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(all = 20.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.weight(weight = 1f),
                text = "Мои заявки",
                style = MaterialTheme.typography.headlineSmall,
            )
            TextButton(onClick = onRefresh) {
                Text(text = "Обновить")
            }
            TextButton(onClick = onBack) {
                Text(text = "Назад")
            }
        }
        Spacer(modifier = Modifier.height(height = 8.dp))

        when (state) {
            RequestsUiState.Loading -> CenteredBox {
                CircularProgressIndicator()
            }

            is RequestsUiState.Empty -> {
                StatusFilterChips(options = allFilters, selected = state.filter, onSelect = onFilterSelect)
                SyncError(error = state.syncError)
                CenteredBox {
                    Text(text = "Заявок пока нет")
                }
            }

            is RequestsUiState.Content -> {
                StatusFilterChips(options = allFilters, selected = state.filter, onSelect = onFilterSelect)
                SyncError(error = state.syncError)
                if (state.isRefreshing) {
                    Text(
                        text = "Обновление статусов…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LazyColumn(modifier = Modifier.weight(weight = 1f)) {
                    // Ключ – RequestId: Compose узнаёт ту же заявку после смены статуса (П8)
                    items(items = state.items, key = { item -> item.id.value }) { item ->
                        RequestCard(item = item)
                    }
                }
            }
        }
    }
}

@Composable
private fun RequestCard(
    item: RequestItem,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.padding(all = 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    modifier = Modifier.weight(weight = 1f),
                    text = item.serverId?.let { id -> "Заявка №${id.value}" } ?: "Новая заявка",
                    style = MaterialTheme.typography.titleSmall,
                )
                DeliveryBadge(delivery = item.delivery)
                Spacer(modifier = Modifier.width(width = 6.dp))
                StatusBadge(status = item.status)
            }
            item.rejectReason?.let { reason ->
                Text(
                    text = "Причина отказа: $reason",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(modifier = Modifier.height(height = 4.dp))
            Text(
                text = item.comment,
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                text = "Адрес: ${item.address}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = TimeFormat.relative(instant = item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun StatusFilterChips(
    options: List<StatusFilter>,
    selected: StatusFilter,
    onSelect: (StatusFilter) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.horizontalScroll(state = rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        options.forEach { option ->
            FilterChip(
                selected = option == selected,
                onClick = { onSelect(option) },
                label = {
                    Text(text = option.title)
                },
            )
        }
    }
    Spacer(modifier = Modifier.height(height = 8.dp))
}

@Composable
private fun SyncError(error: DataError?) {
    error?.let { value ->
        Text(
            text = "Статусы не обновлены: ${ErrorTexts.data(error = value)}",
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodySmall,
        )
        Spacer(modifier = Modifier.height(height = 8.dp))
    }
}
