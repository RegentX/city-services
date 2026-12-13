package ru.course.cityservices.ui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/** Занимает оставшуюся высоту колонки и ставит содержимое в центр: загрузка, пустой список, ошибка. */
@Composable
fun ColumnScope.CenteredBox(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .weight(weight = 1f),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** Сообщение и кнопка «Повторить». */
@Composable
fun RetryMessage(
    text: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = text,
            color = color,
        )
        Spacer(modifier = Modifier.height(height = 8.dp))
        OutlinedButton(onClick = onRetry) {
            Text(text = "Повторить")
        }
    }
}
