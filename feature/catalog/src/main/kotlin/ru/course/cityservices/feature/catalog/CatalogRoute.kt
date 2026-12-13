package ru.course.cityservices.feature.catalog

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ru.course.cityservices.domain.model.ServiceId

/**
 * Связывает CatalogViewModel с CatalogScreen. Переходы приходят лямбдами:
 * модуль каталога не знает маршрутов других экранов
 */
@Composable
fun CatalogRoute(
    viewModel: CatalogViewModel,
    onOpenService: (ServiceId) -> Unit,
    onOpenRequests: () -> Unit,
    onOpenNotifications: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    CatalogScreen(
        state = state,
        onOpenService = { service ->
            viewModel.onServiceOpen(id = service.id)
            onOpenService(service.id)
        },
        onOpenRequests = onOpenRequests,
        onOpenNotifications = onOpenNotifications,
        onRetry = viewModel::onRetry,
        onLogout = viewModel::onLogout,
    )
}
