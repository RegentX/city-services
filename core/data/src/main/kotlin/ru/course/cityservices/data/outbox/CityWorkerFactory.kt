package ru.course.cityservices.data.outbox

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters

/**
 * Фабрика задач для Configuration.Provider (ADR-002): передаёт OutboxWorker его зависимости.
 * Для чужих классов возвращает null – тогда WorkManager создаёт задачу сам
 */
internal class CityWorkerFactory(private val sender: () -> OutboxSender) : WorkerFactory() {

    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker? = when (workerClassName) {
        OutboxWorker::class.java.name -> OutboxWorker(
            context = appContext,
            params = workerParameters,
            sender = sender(),
        )

        else -> null
    }
}
