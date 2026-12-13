package ru.course.cityservices.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Запросы к таблице requests (раздел 6.2). Все чтения отбираются по userId (П3).
// У каждой записи один хозяин (ADR-003): он указан в комментарии к методу
@Dao
internal interface RequestDao {

    @Query(value = "SELECT * FROM requests WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long): Flow<List<RequestEntity>>

    /** Снимок заявок пользователя для сопоставления с ответом сервера (RequestSyncImpl). */
    @Query(value = "SELECT * FROM requests WHERE userId = :userId")
    suspend fun listForUser(userId: Long): List<RequestEntity>

    @Query(value = "SELECT * FROM requests WHERE userId = :userId AND delivery = 'PENDING' ORDER BY createdAt")
    suspend fun pendingForUser(userId: Long): List<RequestEntity>

    /** Новая заявка в очереди. Вызывает только RoomRequestRepository.enqueue. */
    @Insert
    suspend fun insert(entity: RequestEntity)

    /** Результат отправки. Вызывает только OutboxSender. */
    @Query(
        value = "UPDATE requests SET serverId = :serverId, delivery = :delivery, rejectReason = :reason WHERE id = :id",
    )
    suspend fun updateDelivery(id: String, serverId: Long?, delivery: String, reason: String?)

    /** Новый статус с сервера. Вызывает только RequestSyncImpl. */
    @Query(value = "UPDATE requests SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    /** Заявка, которую сервер знает, а устройство нет. Вызывает только RequestSyncImpl. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFromServer(entity: RequestEntity)
}
