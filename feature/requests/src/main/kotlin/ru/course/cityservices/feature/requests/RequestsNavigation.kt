package ru.course.cityservices.feature.requests

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import kotlinx.serialization.Serializable

/** Маршрут истории заявок. */
@Serializable
data object Requests

/** Экран истории заявок в графе сеанса. Переход назад приходит лямбдой (ADR-005). */
fun NavGraphBuilder.requestsScreen(
    viewModelFactory: ViewModelProvider.Factory,
    onBack: () -> Unit,
) {
    composable<Requests> {
        RequestsRoute(
            viewModel = viewModel(factory = viewModelFactory),
            onBack = onBack,
        )
    }
}
