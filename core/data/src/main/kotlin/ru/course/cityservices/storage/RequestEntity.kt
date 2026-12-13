package ru.course.cityservices.storage

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Строка таблицы requests (раздел 7.3 документа этапа 3).
 * id – UUID для заявок с устройства или "server-<номер>" для заявок с сервера.
 * status и delivery хранятся именами перечислений RequestStatus и DeliveryState
 */
@Entity(
    tableName = "requests",
    indices = [Index(value = ["userId"])],
)
internal data class RequestEntity(
    @PrimaryKey val id: String,
    val serverId: Long?,
    val userId: Long,
    val serviceId: Long,
    val comment: String,
    val address: String,
    val createdAt: Long,
    val status: String,
    val delivery: String,
    val rejectReason: String?,
)
