package ru.course.cityservices.data.sync

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.ErrorSource
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.RequestSync
import ru.course.cityservices.domain.StatusRules
import ru.course.cityservices.domain.StatusTransition
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.network.parseRequestStatus
import ru.course.cityservices.storage.NotificationDao
import ru.course.cityservices.storage.NotificationEntity
import ru.course.cityservices.storage.RequestDao
import ru.course.cityservices.storage.RequestEntity
import ru.course.cityservices.storage.TransactionRunner
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Синхронизация статусов заявок одного пользователя (ADR-007, раздел 9.3).
 * Пишет status заявок, строки серверных заявок и новые уведомления (ADR-003).
 * serverId, delivery и rejectReason не трогает: их хозяин – OutboxSender
 */
internal class RequestSyncImpl(
    private val userId: UserId,
    private val source: RequestUpdatesSource,
    private val requestDao: RequestDao,
    private val notificationDao: NotificationDao,
    private val transactions: TransactionRunner,
    private val analytics: Analytics,
    private val clock: Clock = Clock.System,
    private val restartPause: Duration = 30.seconds,
) : RequestSync {

    override val status: StateFlow<SyncStatus> = source.status

    override fun refreshNow() {
        source.refreshNow()
    }

    /**
     * Запускает приём обновлений в области сеанса. Выход пользователя отменяет scope и опрос.
     * Ответы применяет один collect по очереди, поэтому два apply() одновременно не выполняются.
     * Непредвиденная ошибка не останавливает синхронизацию до конца сеанса: ошибка применения
     * пропускает один ответ, ошибка источника перезапускает его после паузы restartPause
     */
    fun start(scope: CoroutineScope): Job = scope.launch {
        source.updates()
            .retryWhen { cause, _ ->
                if (cause is CancellationException) return@retryWhen false

                analytics.track(event = AnalyticsEvent.UnexpectedError(source = ErrorSource.SYNC_UPDATES, reason = cause.toString()))
                delay(duration = restartPause)
                true
            }
            .collect { dtos -> applySafely(dtos = dtos) }
    }

    private suspend fun applySafely(dtos: List<RequestDto>) {
        try {
            apply(dtos = dtos)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            // Транзакция откатилась: следующий опрос применит ответ снова
            analytics.track(event = AnalyticsEvent.UnexpectedError(source = ErrorSource.SYNC_APPLY, reason = error.toString()))
        }
    }

    /**
     * Применяет ответ сервера в одной транзакции (раздел 3.2 ADR-007).
     * Локальные заявки, которых нет в ответе, не удаляются: отсутствие не доказывает удаление
     */
    suspend fun apply(dtos: List<RequestDto>) {
        val events = transactions.inTransaction {
            val local = requestDao.listForUser(userId = userId.value).associateBy { row -> row.id }

            dtos
                // Чужие заявки в ответе – ошибка сервера; записывать их пользователю нельзя
                .filter { dto -> dto.userId == userId.value }
                .flatMap { dto -> applyOne(dto = dto, local = local[syncKey(dto = dto)]) }
        }
        // Аналитика – после фиксации транзакции: откат не должен оставлять событий
        events.forEach { event -> analytics.track(event = event) }
    }

    private suspend fun applyOne(dto: RequestDto, local: RequestEntity?): List<AnalyticsEvent> {
        val to = when (val parsed = parseRequestStatus(raw = dto.status)) {
            is Outcome.Success -> parsed.value
            is Outcome.Failure -> return listOf(parsed.error)
        }

        if (local == null) {
            // Новая серверная заявка: вставить без уведомления
            requestDao.insertFromServer(entity = dto.toServerEntity(status = to))
            return emptyList()
        }

        val from = RequestStatus.fromName(name = local.status)
            // Нечитаемый локальный статус: сервер – источник истины, уведомление без from невозможно
            ?: return writeStatus(id = local.id, to = to, notifyFrom = null)

        return when (StatusRules.classify(from = from, to = to)) {
            StatusTransition.UNCHANGED -> emptyList()

            StatusTransition.FORWARD,
            StatusTransition.FORWARD_SKIPPED,
            -> writeStatus(id = local.id, to = to, notifyFrom = from)

            // Шаг назад – нарушение договорённости: локальный статус не меняется. Иначе следующий
            // законный шаг вперёд к тому же статусу отбросил бы уникальный индекс (requestId, toStatus)
            StatusTransition.BACKWARD ->
                listOf(AnalyticsEvent.ContractViolation(field = AnalyticsEvent.ContractViolation.STATUS_FIELD, value = "${from.name}->${to.name}"))
        }
    }

    /** Новый статус и, если задан notifyFrom, одно уведомление о переходе. */
    private suspend fun writeStatus(id: String, to: RequestStatus, notifyFrom: RequestStatus?): List<AnalyticsEvent> {
        requestDao.updateStatus(id = id, status = to.name)

        if (notifyFrom != null) {
            // Уникальный индекс (requestId, toStatus) отбросит повтор того же перехода
            notificationDao.insert(
                entity = NotificationEntity(
                    userId = userId.value,
                    requestId = id,
                    fromStatus = notifyFrom.name,
                    toStatus = to.name,
                    createdAt = clock.now().toEpochMilliseconds(),
                ),
            )
        }

        return listOf(AnalyticsEvent.StatusChanged(id = RequestId(value = id), to = to))
    }

    private fun RequestDto.toServerEntity(status: RequestStatus): RequestEntity = RequestEntity(
        id = syncKey(dto = this),
        serverId = id,
        userId = userId,
        serviceId = serviceId,
        comment = comment,
        address = address,
        createdAt = createdAt,
        status = status.name,
        delivery = DeliveryState.DELIVERED.name,
        rejectReason = null,
    )

    companion object {

        /**
         * Ключ сопоставления (раздел 7.4): clientRequestId, если он есть, иначе "server-<номер>".
         * Ключ детерминирован: повторный опрос находит ту же строку
         */
        fun syncKey(dto: RequestDto): String = dto.clientRequestId ?: "server-${dto.id}"
    }
}
