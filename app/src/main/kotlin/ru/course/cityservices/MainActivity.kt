package ru.course.cityservices

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ru.course.cityservices.di.AppGraph
import ru.course.cityservices.di.SessionState
import ru.course.cityservices.navigation.CityServicesRoot
import ru.course.cityservices.ui.theme.CityServicesTheme

class MainActivity : ComponentActivity() {

    private val graph: AppGraph
        get() = (application as CityServicesApplication).graph

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        setContent {
            CityServicesTheme {
                CityServicesRoot(appGraph = graph)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()

        // Пользователь закрыл Activity («Назад»): ViewModel и стек экранов сеанса больше не нужны,
        // но сеанс остаётся открытым. При повороте isFinishing = false, и ViewModel сохраняются (ADR-005)
        if (isFinishing) {
            (graph.sessionManager.state.value as? SessionState.LoggedIn)?.graph?.viewModelStore?.clear()
        }
    }
}
