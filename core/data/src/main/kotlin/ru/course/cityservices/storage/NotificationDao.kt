package ru.course.cityservices.storage

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

// Запросы к таблице notifications (раздел 6.2). Все чтения и отметка о прочтении отбираются по userId
@Dao
internal interface NotificationDao {

    @Query(value = "SELECT * FROM notifications WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeForUser(userId: Long): Flow<List<NotificationEntity>>

    @Query(value = "SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0")
    fun unreadCount(userId: Long): Flow<Int>

    /** Уникальный индекс (requestId, toStatus) защищает от дублей: повтор игнорируется. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entity: NotificationEntity)

    @Query(value = "UPDATE notifications SET isRead = 1 WHERE id = :id AND userId = :userId")
    suspend fun markRead(id: Long, userId: Long)
}
