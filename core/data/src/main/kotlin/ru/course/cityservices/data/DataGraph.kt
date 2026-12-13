package ru.course.cityservices.data

import android.content.Context
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.WorkerFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.course.cityservices.analytic.LogcatAnalytics
import ru.course.cityservices.data.outbox.CityWorkerFactory
import ru.course.cityservices.data.outbox.OutboxReconciler
import ru.course.cityservices.data.outbox.OutboxScheduler
import ru.course.cityservices.data.outbox.OutboxSender
import ru.course.cityservices.data.outbox.WorkManagerOutboxScheduler
import ru.course.cityservices.data.sync.PollingUpdatesSource
import ru.course.cityservices.data.sync.RequestSyncImpl
import ru.course.cityservices.data.sync.isAwaitingStatus
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.NotificationRepository
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestSync
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.FakeApi
import ru.course.cityservices.storage.AppDatabase
import ru.course.cityservices.storage.RoomTransactionRunner
import ru.course.cityservices.storage.SessionStore

/**
 * Единственный публичный вход в :core:data (раздел 6.2). Объекты процесса создаются один раз,
 * хранилища пользователя – по запросу с UserId. Остальные типы модуля объявлены internal,
 * наружу выходят только доменные интерфейсы (раздел 3)
 */
class DataGraph(context: Context) {

    private val appContext = context.applicationContext

    private val api: CityApi by lazy { FakeApi() }

    private val database: AppDatabase by lazy { AppDatabase.create(context = appContext) }

    private val outboxScheduler: OutboxScheduler = WorkManagerOutboxScheduler(context = appContext)

    private val outboxSender: OutboxSender by lazy {
        OutboxSender(
            api = api,
            dao = database.requestDao(),
            sessions = sessionRepository,
            analytics = analytics,
        )
    }

    // Приложение видно, если хотя бы одна Activity не ниже STARTED (таблица 3.1 ADR-007)
    private val isAppVisible: Flow<Boolean> by lazy {
        ProcessLifecycleOwner.get().lifecycle.currentStateFlow.map { state ->
            state.isAtLeast(state = Lifecycle.State.STARTED)
        }
    }

    val analytics: Analytics = LogcatAnalytics()

    val sessionRepository: SessionRepository by lazy {
        SessionRepositoryImpl(api = api, storage = SessionStore(context = appContext), analytics = analytics)
    }

    val catalogRepository: CatalogRepository by lazy { CatalogRepositoryImpl(api = api) }

    /** Отдаётся WorkManager через Configuration.Provider в CityServicesApplication. */
    val workerFactory: WorkerFactory = CityWorkerFactory(sender = { outboxSender })

    fun requestRepository(userId: UserId): RequestRepository =
        RoomRequestRepository(userId = userId, dao = database.requestDao(), scheduler = outboxScheduler)

    fun notificationRepository(userId: UserId): NotificationRepository =
        RoomNotificationRepository(userId = userId, dao = database.notificationDao())

    /** Ставит задачу доставки, если у пользователя остались PENDING-заявки (таблица 3.4 ADR-006). */
    suspend fun reconcileOutbox(userId: UserId) {
        OutboxReconciler(userId = userId, dao = database.requestDao(), scheduler = outboxScheduler).reconcile()
    }

    /**
     * Синхронизация статусов пользователя. Опрос запускается в scope сеанса:
     * отмена scope при выходе останавливает его (ADR-007)
     */
    fun requestSync(userId: UserId, scope: CoroutineScope): RequestSync {
        val requestDao = database.requestDao()
        val source = PollingUpdatesSource(
            api = api,
            userId = userId,
            isAppVisible = isAppVisible,
            hasActiveRequests = requestDao.observeForUser(userId = userId.value).map { rows ->
                rows.any { row -> row.isAwaitingStatus() }
            },
        )
        val sync = RequestSyncImpl(
            userId = userId,
            source = source,
            requestDao = requestDao,
            notificationDao = database.notificationDao(),
            transactions = RoomTransactionRunner(database = database),
            analytics = analytics,
        )
        sync.start(scope = scope)

        return sync
    }
}
