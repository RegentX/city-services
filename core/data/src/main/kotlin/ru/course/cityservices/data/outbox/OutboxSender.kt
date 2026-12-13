package ru.course.cityservices.data.outbox

import kotlinx.coroutines.flow.first
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.dto.ApiError
import ru.course.cityservices.network.dto.CreateRequestDto
import ru.course.cityservices.storage.RequestDao
import ru.course.cityservices.storage.RequestEntity
import java.io.IOException

/** Итог одного прохода по очереди. */
internal enum class OutboxResult {

    /** Очередь пуста или сеанса нет: повторять не нужно. */
    DONE,

    /** Сбой сети: заявки остались PENDING, WorkManager повторит задачу после паузы. */
    RETRY,
}

/**
 * Отправляет PENDING-заявки текущего пользователя по одной, пока очередь не опустеет (ADR-006).
 * Единственный, кто пишет serverId, delivery и rejectReason (ADR-003).
 * Не зависит от WorkManager: логика проверяется на JVM, OutboxWorker только вызывает её
 */
internal class OutboxSender(
    private val api: CityApi,
    private val dao: RequestDao,
    private val sessions: SessionRepository,
    private val analytics: Analytics,
) {

    suspend fun sendAll(): OutboxResult {
        // Без сеанса заявки ждут следующего входа того же пользователя (раздел 4 документа этапа 3)
        val userId = sessions.session.first()?.userId?.value ?: return OutboxResult.DONE

        // Очередь читается заново после каждой заявки: так в проход попадают заявки,
        // добавленные во время отправки
        while (true) {
            val next = dao.pendingForUser(userId = userId).firstOrNull() ?: return OutboxResult.DONE

            if (!send(entity = next)) {
                return OutboxResult.RETRY
            }
        }
    }

    /**
     * false – сбой сети, заявка осталась PENDING. Другие исключения (ошибка программы или базы)
     * не перехватываются: задача WorkManager завершается с ошибкой, заявка остаётся PENDING
     * и уходит при следующей постановке задачи
     */
    private suspend fun send(entity: RequestEntity): Boolean {
        val body = CreateRequestDto(
            clientRequestId = entity.id,
            userId = entity.userId,
            serviceId = entity.serviceId,
            comment = entity.comment,
            address = entity.address,
        )

        try {
            val created = api.createRequest(body = body)
            dao.updateDelivery(id = entity.id, serverId = created.id, delivery = DeliveryState.DELIVERED.name, reason = null)
            analytics.track(event = AnalyticsEvent.RequestDelivered(id = RequestId(value = entity.id)))
        } catch (rejected: ApiError.Rejected) {
            // Повтор с теми же данными не поможет: заявка уходит из очереди с причиной отказа
            dao.updateDelivery(
                id = entity.id,
                serverId = null,
                delivery = DeliveryState.REJECTED.name,
                reason = rejected.reason,
            )
            analytics.track(event = AnalyticsEvent.RequestRejected(id = RequestId(value = entity.id)))
        } catch (_: IOException) {
            // Ответ мог потеряться после регистрации заявки: повтор с тем же ключом не создаст дубль
            return false
        }

        return true
    }
}
