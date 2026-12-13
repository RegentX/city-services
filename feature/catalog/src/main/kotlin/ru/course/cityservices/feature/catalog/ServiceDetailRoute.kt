package ru.course.cityservices.feature.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Связывает ServiceDetailViewModel с ServiceDetailScreen. ViewModel создаёт фабрика из UserGraph. */
@Composable
fun ServiceDetailRoute(
    viewModel: ServiceDetailViewModel,
    onBack: () -> Unit,
    onQueued: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val currentOnQueued by rememberUpdatedState(newValue = onQueued)

    // Queued – разовый результат: переход к истории, затем ViewModel узнаёт, что он обработан
    val queued = state as? ServiceDetailUiState.Queued
    LaunchedEffect(queued) {
        if (queued != null) {
            viewModel.onQueuedHandled()
            currentOnQueued()
        }
    }

    ServiceDetailScreen(
        state = state,
        onCommentChange = viewModel::onCommentChange,
        onAddressChange = viewModel::onAddressChange,
        onSubmit = viewModel::onSubmit,
        onRetry = viewModel::onRetry,
        onBack = onBack,
    )
}
