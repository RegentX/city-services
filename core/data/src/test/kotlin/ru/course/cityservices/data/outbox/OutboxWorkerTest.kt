package ru.course.cityservices.data.outbox

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import ru.course.cityservices.data.FakeAnalytics
import ru.course.cityservices.data.FakeCityApi
import ru.course.cityservices.data.FakeRequestDao
import ru.course.cityservices.data.FakeSessionStorage
import ru.course.cityservices.data.SessionRepositoryImpl
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.storage.RequestEntity
import java.io.IOException

// OutboxWorker создаётся через CityWorkerFactory, как в приложении (Robolectric + work-testing)
@RunWith(RobolectricTestRunner::class)
class OutboxWorkerTest {

    private val context: Context = RuntimeEnvironment.getApplication()
    private val api = FakeCityApi()
    private val dao = FakeRequestDao()

    private val factory = CityWorkerFactory(
        sender = {
            OutboxSender(
                api = api,
                dao = dao,
                sessions = SessionRepositoryImpl(
                    api = api,
                    storage = FakeSessionStorage(
                        initial = Session(userId = UserId(value = 1L), username = "RUT", displayName = "RUT MIIT"),
                    ),
                    analytics = FakeAnalytics(),
                ),
                analytics = FakeAnalytics(),
            )
        },
    )

    private fun outboxWorker(): ListenableWorker =
        TestListenableWorkerBuilder<OutboxWorker>(context = context).setWorkerFactory(factory).build()

    @Test
    fun `пустая очередь - задача успешна`() = runBlocking<Unit> {
        val worker = outboxWorker()

        assertTrue(worker is OutboxWorker)
        assertEquals(ListenableWorker.Result.success(), worker.startWork().get())
    }

    @Test
    fun `сбой сети - задача повторяется`() = runBlocking<Unit> {
        dao.insert(
            entity = RequestEntity(
                id = "a",
                serverId = null,
                userId = 1L,
                serviceId = 1L,
                comment = "Снег не убран",
                address = "ул. Ленина, 12",
                createdAt = 1L,
                status = "CREATED",
                delivery = "PENDING",
                rejectReason = null,
            ),
        )
        api.createResult = { throw IOException("Сеть недоступна") }

        assertEquals(ListenableWorker.Result.retry(), outboxWorker().startWork().get())
    }

    @Test
    fun `чужой класс задачи фабрика не создаёт - WorkManager создаёт его сам`() {
        val worker = TestListenableWorkerBuilder<OtherWorker>(context = context).setWorkerFactory(factory).build()

        assertTrue(worker is OtherWorker)
    }
}

/** Задача другого класса: её создаёт стандартная фабрика WorkManager через конструктор. */
class OtherWorker(context: Context, params: WorkerParameters) : Worker(context, params) {

    override fun doWork(): Result = Result.success()
}
