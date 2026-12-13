package ru.course.cityservices.feature.notifications

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.ui.component.CenteredBox
import ru.course.cityservices.util.TimeFormat

/** Экран уведомлений. Получает только состояние и обработчики (ADR-004). */
@Composable
fun NotificationsScreen(
    state: NotificationsUiState,
    onNotificationClick: (NotificationId) -> Unit,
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
                text = "Уведомления",
                style = MaterialTheme.typography.headlineSmall,
            )
            TextButton(onClick = onBack) {
                Text(text = "Назад")
            }
        }
        Spacer(modifier = Modifier.height(height = 8.dp))

        when (state) {
            NotificationsUiState.Loading -> CenteredBox {
                CircularProgressIndicator()
            }

            NotificationsUiState.Empty -> CenteredBox {
                Text(text = "Уведомлений пока нет")
            }

            is NotificationsUiState.Content -> LazyColumn(modifier = Modifier.weight(weight = 1f)) {
                // Ключ – NotificationId: после отметки о прочтении Compose узнаёт ту же строку (П8)
                items(items = state.items, key = { item -> item.id.value }) { item ->
                    NotificationCard(item = item, onClick = { onNotificationClick(item.id) })
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(
    item: NotificationItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.padding(all = 16.dp)) {
            Text(
                text = item.text(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold,
            )
            Text(
                text = TimeFormat.relative(instant = item.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
