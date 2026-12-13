package ru.course.cityservices.data.outbox

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters

/**
 * Задача WorkManager: вызывает OutboxSender. Живёт в области процесса и не держит ссылок
 * на UserGraph (раздел 4 документа этапа 3). Создаётся только через CityWorkerFactory
 */
internal class OutboxWorker(
    context: Context,
    params: WorkerParameters,
    private val sender: OutboxSender,
) : CoroutineWorker(appContext = context, params = params) {

    override suspend fun doWork(): Result = sender.sendAll().toWorkerResult()
}

/** Итог прохода → результат задачи WorkManager. Вынесено отдельно, чтобы проверялось на JVM. */
internal fun OutboxResult.toWorkerResult(): ListenableWorker.Result = when (this) {
    OutboxResult.DONE -> ListenableWorker.Result.success()

    OutboxResult.RETRY -> ListenableWorker.Result.retry()
}
