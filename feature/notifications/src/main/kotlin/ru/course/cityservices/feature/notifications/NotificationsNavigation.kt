package ru.course.cityservices.feature.notifications

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Маршрут списка уведомлений. */
@Serializable
data object Notifications

/** Экран уведомлений в графе сеанса. Переход назад приходит лямбдой (ADR-005). */
fun NavGraphBuilder.notificationsScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onBack: () -> Unit,
) {
    composable<Notifications> {
        NotificationsRoute(
            viewModel = viewModel(factory = viewModelFactory),
            onBack = onBack,
        )
    }
}
