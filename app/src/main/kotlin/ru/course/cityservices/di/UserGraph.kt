package ru.course.cityservices.di

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.ErrorSource
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestSync
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.usecase.SubmitRequestUseCase
import ru.course.cityservices.feature.catalog.CatalogViewModel
import ru.course.cityservices.feature.catalog.ServiceDetailViewModel
import ru.course.cityservices.feature.notifications.NotificationsViewModel
import ru.course.cityservices.feature.requests.RequestsViewModel
import java.io.Closeable

/**
 * Объекты области сеанса (раздел 4, ADR-002). Хранилища получают UserId в конструкторе,
 * опрос живёт в scope сеанса. close() отменяет scope и удаляет ViewModel экранов сеанса (ADR-005).
 * Зависимости передаются явно, чтобы граф проверялся на JVM; из DataGraph его собирает AppGraph
 */
class UserGraph(
    val session: Session,
    private val requests: RequestRepository,
    private val notifications: NotificationRepository,
    private val catalog: CatalogRepository,
    sessions: SessionRepository,
    analytics: Analytics,
    syncFactory: (CoroutineScope) -> RequestSync,
    reconcileOutbox: suspend () -> Unit,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModelStoreOwner, Closeable {

    // Непредвиденная ошибка задачи сеанса (например, Room в сверке очереди) уходит в журнал
    // и не завершает процесс; остальные задачи сеанса работают дальше (SupervisorJob)
    private val errors = CoroutineExceptionHandler { _, error ->
        analytics.track(event = AnalyticsEvent.UnexpectedError(source = ErrorSource.SESSION, reason = error.toString()))
    }

    // Область корутин сеанса: опрос статусов и задачи сеанса
    internal val scope: CoroutineScope = CoroutineScope(context = SupervisorJob() + dispatcher + errors)

    internal val sync: RequestSync = syncFactory(scope)

    internal val submitRequest: SubmitRequestUseCase = SubmitRequestUseCase(requests = requests, analytics = analytics)

    override val viewModelStore: ViewModelStore = ViewModelStore()

    // Фабрики ViewModel экранов сеанса: ViewModel получают хранилища этого пользователя (ADR-005)

    val catalogViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            CatalogViewModel(
                displayName = session.displayName,
                catalog = catalog,
                notifications = notifications,
                sessions = sessions,
                analytics = analytics,
            )
        }
    }

    /** serviceId приходит из маршрута ServiceDetail; ViewModel создаётся для каждой записи стека. */
    fun serviceDetailViewModelFactory(serviceId: ServiceId): ViewModelProvider.Factory = viewModelFactory {
        initializer {
            ServiceDetailViewModel(serviceId = serviceId, catalog = catalog, submitRequest = submitRequest)
        }
    }

    val requestsViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { RequestsViewModel(requests = requests, sync = sync) }
    }

    val notificationsViewModelFactory: ViewModelProvider.Factory = viewModelFactory {
        initializer { NotificationsViewModel(notifications = notifications) }
    }

    init {
        // Заявки, оставшиеся в очереди с прошлого сеанса, снова ставятся на отправку (ADR-006)
        scope.launch { reconcileOutbox() }
    }

    override fun close() {
        scope.cancel()
        viewModelStore.clear()
    }
}
