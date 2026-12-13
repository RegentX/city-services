package ru.course.cityservices.data.outbox

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Ставит задачу отправки очереди заявок. Интерфейс нужен, чтобы хранилища проверялись на JVM. */
internal fun interface OutboxScheduler {

    fun schedule()
}

/**
 * Уникальная задача WorkManager (ADR-006, п. 2): условие «есть сеть», экспоненциальная пауза.
 * Политика APPEND_OR_REPLACE, а не KEEP: работающая задача могла уже прочитать пустую очередь
 * и завершается, поэтому новая заявка ставит следующую задачу в цепочку после неё.
 * Две задачи одновременно не запускаются. Лишний проход по пустой очереди безопасен:
 * повтор с тем же clientRequestId не создаёт дубль на сервере
 */
internal class WorkManagerOutboxScheduler(private val context: Context) : OutboxScheduler {

    override fun schedule() {
        WorkManager.getInstance(context).enqueueUniqueWork(
            uniqueWorkName = UNIQUE_WORK_NAME,
            existingWorkPolicy = EXISTING_WORK_POLICY,
            request = outboxWorkRequest(),
        )
    }

    companion object {

        const val UNIQUE_WORK_NAME = "outbox"

        const val BACKOFF_SECONDS = 10L

        val EXISTING_WORK_POLICY = ExistingWorkPolicy.APPEND_OR_REPLACE
    }
}

/** Описание задачи отправки. Вынесено отдельно, чтобы параметры задачи проверялись тестом. */
internal fun outboxWorkRequest(): OneTimeWorkRequest =
    OneTimeWorkRequestBuilder<OutboxWorker>()
        .setConstraints(Constraints(requiredNetworkType = NetworkType.CONNECTED))
        .setBackoffCriteria(
            backoffPolicy = BackoffPolicy.EXPONENTIAL,
            backoffDelay = WorkManagerOutboxScheduler.BACKOFF_SECONDS,
            timeUnit = TimeUnit.SECONDS,
        )
        .build()
