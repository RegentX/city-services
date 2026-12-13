package ru.course.cityservices.feature.catalog

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import kotlinx.serialization.Serializable
import ru.course.cityservices.domain.model.ServiceId

/** Маршрут каталога – стартовый экран сеанса. */
@Serializable
data object Catalog

/**
 * Маршрут карточки услуги. В маршруте лежит только номер услуги, а не объект:
 * Navigation сохраняет его в SavedStateHandle, и он переживает остановку процесса (П6, ADR-005)
 */
@Serializable
data class ServiceDetail(val serviceId: Long)

/**
 * Экраны модуля каталога в графе сеанса. Переходы к экранам других модулей приходят лямбдами:
 * модуль не знает их маршрутов, граф собирает `:app` (ADR-005, ADR-008).
 * ViewModel создаётся для записи стека, поэтому у каждой открытой карточки своя форма
 */
fun NavGraphBuilder.catalogScreens(
    catalogViewModelFactory: ViewModelProvider.Factory,
    serviceDetailViewModelFactory: (ServiceId) -> ViewModelProvider.Factory,
    onOpenService: (ServiceId) -> Unit,
    onOpenRequests: () -> Unit,
    onOpenNotifications: () -> Unit,
    onBack: () -> Unit,
    onQueued: () -> Unit,
) {
    composable<Catalog> {
        CatalogRoute(
            viewModel = viewModel(factory = catalogViewModelFactory),
            onOpenService = onOpenService,
            onOpenRequests = onOpenRequests,
            onOpenNotifications = onOpenNotifications,
        )
    }

    composable<ServiceDetail> { entry ->
        val route = entry.toRoute<ServiceDetail>()

        ServiceDetailRoute(
            viewModel = viewModel(factory = serviceDetailViewModelFactory(ServiceId(value = route.serviceId))),
            onBack = onBack,
            onQueued = onQueued,
        )
    }
}
