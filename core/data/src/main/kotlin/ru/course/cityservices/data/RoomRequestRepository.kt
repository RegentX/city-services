package ru.course.cityservices.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import ru.course.cityservices.data.outbox.OutboxScheduler
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceRequest
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.RequestDao
import ru.course.cityservices.storage.toDomainOrNull
import ru.course.cityservices.storage.toPendingEntity
import java.util.UUID
import kotlin.time.Clock

/**
 * Заявки одного пользователя (ADR-002). Пишет только новые строки очереди (ADR-003):
 * отправку, статус и причину отказа меняют OutboxSender и RequestSyncImpl
 */
internal class RoomRequestRepository(
    private val userId: UserId,
    private val dao: RequestDao,
    private val scheduler: OutboxScheduler,
    private val clock: Clock = Clock.System,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : RequestRepository {

    override fun observeMine(): Flow<List<ServiceRequest>> =
        dao.observeForUser(userId = userId.value).map { entities ->
            entities.mapNotNull { entity -> entity.toDomainOrNull() }
        }

    override suspend fun enqueue(draft: RequestDraft): RequestId {
        val id = RequestId(value = newId())
        dao.insert(entity = draft.toPendingEntity(id = id, userId = userId, createdAt = clock.now()))
        scheduler.schedule()

        return id
    }
}
