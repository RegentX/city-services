package ru.course.cityservices.data.outbox

import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.RequestDao

/**
 * Закрывает разрыв между записью в Room и постановкой задачи (таблица 3.4 ADR-006):
 * при создании сеанса ставит задачу, если у пользователя остались PENDING-заявки
 */
internal class OutboxReconciler(
    private val userId: UserId,
    private val dao: RequestDao,
    private val scheduler: OutboxScheduler,
) {

    suspend fun reconcile() {
        if (dao.pendingForUser(userId = userId.value).isNotEmpty()) {
            scheduler.schedule()
        }
    }
}
