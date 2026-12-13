package ru.course.cityservices.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.course.cityservices.di.AppGraph
import ru.course.cityservices.di.SessionState
import ru.course.cityservices.feature.auth.LoginRoute

/**
 * Корень приложения (раздел 10, ADR-005). Показывает заставку, вход или экраны сеанса по SessionState.
 * Вход и выход меняют SessionState, а не стек навигации
 */
@Composable
fun CityServicesRoot(appGraph: AppGraph) {
    val sessionState by appGraph.sessionManager.state.collectAsStateWithLifecycle()

    Scaffold { innerPadding ->
        Box(modifier = Modifier.padding(paddingValues = innerPadding)) {
            when (val state = sessionState) {
                SessionState.Restoring -> SplashScreen()

                SessionState.LoggedOut -> LoginRoute(
                    viewModel = viewModel(factory = appGraph.loginViewModelFactory),
                )

                // Новый пользователь получает новый NavHost. NavHost хранит ViewModel записей стека
                // в ViewModelStore графа сеанса: поворот их сохраняет, UserGraph.close() удаляет
                is SessionState.LoggedIn -> key(state.graph.session.userId) {
                    CompositionLocalProvider(LocalViewModelStoreOwner provides state.graph) {
                        SessionNavHost(graph = state.graph)
                    }
                }
            }
        }
    }
}

@Composable
private fun SplashScreen() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}
