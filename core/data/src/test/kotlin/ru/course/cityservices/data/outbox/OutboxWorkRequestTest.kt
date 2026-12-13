package ru.course.cityservices.data.outbox

import androidx.work.BackoffPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import org.junit.Assert.assertEquals
import org.junit.Test

class OutboxWorkRequestTest {

    @Test
    fun `задача отправки ждёт сеть и повторяется с экспоненциальной паузой`() {
        val spec = outboxWorkRequest().workSpec

        assertEquals(OutboxWorker::class.java.name, spec.workerClassName)
        assertEquals(NetworkType.CONNECTED, spec.constraints.requiredNetworkType)
        assertEquals(BackoffPolicy.EXPONENTIAL, spec.backoffPolicy)
        assertEquals(WorkManagerOutboxScheduler.BACKOFF_SECONDS * 1_000L, spec.backoffDelayDuration)
    }

    @Test
    fun `новая заявка встаёт в цепочку за работающей задачей, а не теряется`() {
        assertEquals(ExistingWorkPolicy.APPEND_OR_REPLACE, WorkManagerOutboxScheduler.EXISTING_WORK_POLICY)
    }

    @Test
    fun `итог прохода переводится в результат задачи`() {
        assertEquals(ListenableWorker.Result.success(), OutboxResult.DONE.toWorkerResult())
        assertEquals(ListenableWorker.Result.retry(), OutboxResult.RETRY.toWorkerResult())
    }
}
