package ru.course.cityservices.feature.requests

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Связывает RequestsViewModel с RequestsScreen. Переход назад приходит лямбдой. */
@Composable
fun RequestsRoute(
    viewModel: RequestsViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    RequestsScreen(
        state = state,
        onFilterSelect = viewModel::onFilterSelect,
        onRefresh = viewModel::onRefresh,
        onBack = onBack,
    )
}
