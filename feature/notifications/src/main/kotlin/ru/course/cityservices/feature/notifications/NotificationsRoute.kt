package ru.course.cityservices.feature.notifications

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Связывает NotificationsViewModel с NotificationsScreen. Переход назад приходит лямбдой. */
@Composable
fun NotificationsRoute(
    viewModel: NotificationsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    NotificationsScreen(
        state = state,
        onNotificationClick = viewModel::onNotificationClick,
        onBack = onBack,
    )
}
