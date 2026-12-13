package ru.course.cityservices.storage

import androidx.room.withTransaction

/**
 * Выполняет блок в одной транзакции базы. Вызовы DAO внутри блока либо применяются все, либо ни один.
 * Интерфейс нужен JVM-тестам: фейк выполняет блок без базы
 */
internal interface TransactionRunner {

    suspend fun <T> inTransaction(block: suspend () -> T): T
}

/** Транзакция Room: suspend-методы DAO внутри блока работают в той же транзакции. */
internal class RoomTransactionRunner(private val database: AppDatabase) : TransactionRunner {

    override suspend fun <T> inTransaction(block: suspend () -> T): T = database.withTransaction(block = block)
}
