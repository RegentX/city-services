package ru.course.cityservices.storage

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Строка таблицы notifications (раздел 7.3 документа этапа 3).
 * Уникальный индекс (requestId, toStatus) не даёт создать два уведомления об одном переходе
 */
@Entity(
    tableName = "notifications",
    foreignKeys = [
        ForeignKey(
            entity = RequestEntity::class,
            parentColumns = ["id"],
            childColumns = ["requestId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["userId"]),
        Index(value = ["requestId", "toStatus"], unique = true),
    ],
)
internal data class NotificationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: Long,
    val requestId: String,
    val fromStatus: String,
    val toStatus: String,
    val createdAt: Long,
    val isRead: Boolean = false,
)
