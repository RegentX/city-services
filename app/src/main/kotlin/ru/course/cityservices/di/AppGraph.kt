package ru.course.cityservices.di

import android.app.Application
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ru.course.cityservices.data.DataGraph
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.usecase.LoginUseCase
import ru.course.cityservices.feature.auth.LoginViewModel

/**
 * Объекты области процесса (раздел 6.4). Создаётся один раз в CityServicesApplication.
 * Конструктор не запускает корутин: их запускает start()
 */
class AppGraph(app: Application) {

    val data: DataGraph = DataGraph(context = app)

    // Главный поток: UserGraph создаётся и закрывается на том же потоке, что и композиция,
    // которая держит его ViewModelStore (ViewModelStore не потокобезопасен)
    private val appScope: CoroutineScope = CoroutineScope(context = SupervisorJob() + Dispatchers.Main.immediate)

    val sessionManager: SessionManager = SessionManager(
        scope = appScope,
        sessions = data.sessionRepository,
        createGraph = { session -> createUserGraph(session = session) },
    )

    /** Запускает слежение за сеансом. Вызывается после того, как граф доступен приложению. */
    fun start() {
        sessionManager.start()
    }

    /** Вход идёт вне сеанса, поэтому фабрика LoginViewModel живёт здесь, а не в UserGraph. */
    val loginViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { LoginViewModel(login = LoginUseCase(sessions = data.sessionRepository)) }
    }

    private fun createUserGraph(session: Session): UserGraph {
        val userId = session.userId

        return UserGraph(
            session = session,
            requests = data.requestRepository(userId = userId),
            notifications = data.notificationRepository(userId = userId),
            catalog = data.catalogRepository,
            sessions = data.sessionRepository,
            analytics = data.analytics,
            syncFactory = { scope -> data.requestSync(userId = userId, scope = scope) },
            reconcileOutbox = { data.reconcileOutbox(userId = userId) },
        )
    }
}
