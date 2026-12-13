package ru.course.cityservices.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.rememberNavController
import ru.course.cityservices.di.UserGraph
import ru.course.cityservices.feature.catalog.Catalog
import ru.course.cityservices.feature.catalog.ServiceDetail
import ru.course.cityservices.feature.catalog.catalogScreens
import ru.course.cityservices.feature.notifications.Notifications
import ru.course.cityservices.feature.notifications.notificationsScreen
import ru.course.cityservices.feature.requests.Requests
import ru.course.cityservices.feature.requests.requestsScreen

/**
 * Граф экранов сеанса. Модули экранов отдают свои маршруты и функции NavGraphBuilder,
 * а переходы между модулями связывает только `:app` (ADR-005, ADR-008)
 */
@Composable
fun SessionNavHost(graph: UserGraph) {
    val navController = rememberNavController()
    val onBack: () -> Unit = { navController.popIfNotStart() }

    NavHost(navController = navController, startDestination = Catalog) {
        catalogScreens(
            catalogViewModelFactory = graph.catalogViewModelFactory,
            serviceDetailViewModelFactory = graph::serviceDetailViewModelFactory,
            onOpenService = { serviceId -> navController.navigate(route = ServiceDetail(serviceId = serviceId.value)) },
            onOpenRequests = { navController.navigate(route = Requests) },
            onOpenNotifications = { navController.navigate(route = Notifications) },
            onBack = onBack,
            // Карточка уходит из стека: «Назад» из истории ведёт в каталог, а не к отправленной форме
            onQueued = {
                navController.navigate(route = Requests) {
                    popUpTo(route = Catalog)
                }
            },
        )

        requestsScreen(viewModelFactory = graph.requestsViewModelFactory, onBack = onBack)

        notificationsScreen(viewModelFactory = graph.notificationsViewModelFactory, onBack = onBack)
    }
}

// Двойное нажатие «Назад» не должно убрать стартовый каталог и оставить пустой экран
private fun NavController.popIfNotStart() {
    if (previousBackStackEntry != null) popBackStack()
}
