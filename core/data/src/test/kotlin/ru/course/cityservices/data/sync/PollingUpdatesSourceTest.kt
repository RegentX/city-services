package ru.course.cityservices.data.sync

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.data.FakeCityApi
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.dto.RequestDto
import java.io.IOException
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

// Цикл опроса на виртуальном времени runTest: время запросов – в миллисекундах планировщика
class PollingUpdatesSourceTest {

    private val api = FakeCityApi()
    private val visible = MutableStateFlow(value = true)
    private val active = MutableStateFlow(value = true)
    private val received = mutableListOf<List<RequestDto>>()

    /** Время каждого вызова getRequests. */
    private val calls = mutableListOf<Long>()

    private fun TestScope.startSource(failing: () -> Boolean = { false }): PollingUpdatesSource {
        api.requestsResult = {
            calls += testScheduler.currentTime
            if (failing()) throw IOException("Сеть недоступна")
            emptyList()
        }
        val source = PollingUpdatesSource(
            api = api,
            userId = UserId(value = 1L),
            isAppVisible = visible,
            hasActiveRequests = active,
            timeSource = testScheduler.timeSource,
        )
        backgroundScope.launch { source.updates().collect { dtos -> received += dtos } }
        runCurrent()

        return source
    }

    @Test
    fun `опрос каждые 30 секунд при видимом приложении и активных заявках`() = runTest {
        startSource()

        advanceTimeBy(delayTime = 61.seconds)

        assertEquals(listOf(0L, 30_000L, 60_000L), calls)
        assertEquals(3, received.size)
    }

    @Test
    fun `нет запросов, если все заявки выполнены`() = runTest {
        active.value = false
        startSource()

        advanceTimeBy(delayTime = 10.minutes)

        assertTrue(calls.isEmpty())
    }

    @Test
    fun `нет запросов, пока приложение скрыто`() = runTest {
        visible.value = false
        startSource()

        advanceTimeBy(delayTime = 10.minutes)

        assertTrue(calls.isEmpty())
    }

    @Test
    fun `приложение скрыли - опрос остановился, показали после паузы - опрос сразу`() = runTest {
        startSource()
        advanceTimeBy(delayTime = 10.seconds)
        visible.value = false
        advanceTimeBy(delayTime = 5.minutes)

        assertEquals(listOf(0L), calls)

        visible.value = true
        runCurrent()

        assertEquals(listOf(0L, 310_000L), calls)
    }

    @Test
    fun `приложение показали раньше 30 секунд - опрос ждёт остаток паузы`() = runTest {
        startSource()
        advanceTimeBy(delayTime = 5.seconds)
        visible.value = false
        advanceTimeBy(delayTime = 5.seconds)
        visible.value = true

        advanceTimeBy(delayTime = 21.seconds)

        assertEquals(listOf(0L, 30_000L), calls)
    }

    @Test
    fun `пауза удваивается после каждой ошибки и сбрасывается после успеха`() = runTest {
        var fail = true
        val source = startSource(failing = { fail })

        assertEquals(SyncStatus.Failed(error = DataError.Offline), source.status.value)

        // Ошибки в 0, 60 и 180 с: паузы 60 и 120 с
        advanceTimeBy(delayTime = 181.seconds)
        assertEquals(listOf(0L, 60_000L, 180_000L), calls)
        assertTrue(received.isEmpty())

        // Следующая пауза 240 с; после успеха интервал снова 30 с
        fail = false
        advanceTimeBy(delayTime = 240.seconds + 31.seconds)

        assertEquals(listOf(0L, 60_000L, 180_000L, 420_000L, 450_000L), calls)
        assertEquals(SyncStatus.Idle, source.status.value)
    }

    @Test
    fun `refreshNow опрашивает сразу, даже без активных заявок`() = runTest {
        active.value = false
        val source = startSource()
        advanceTimeBy(delayTime = 7.seconds)

        source.refreshNow()
        runCurrent()

        assertEquals(listOf(7_000L), calls)
        assertEquals(1, received.size)
    }

    @Test
    fun `refreshNow во время паузы опрашивает сразу и сдвигает расписание`() = runTest {
        val source = startSource()
        advanceTimeBy(delayTime = 10.seconds)

        source.refreshNow()
        advanceTimeBy(delayTime = 31.seconds)

        assertEquals(listOf(0L, 10_000L, 40_000L), calls)
    }

    @Test
    fun `во время запроса статус Running, после ответа Idle`() = runTest {
        lateinit var source: PollingUpdatesSource
        val statusDuringCall = mutableListOf<SyncStatus>()
        api.requestsResult = {
            statusDuringCall += source.status.value
            emptyList()
        }
        source = PollingUpdatesSource(
            api = api,
            userId = UserId(value = 1L),
            isAppVisible = visible,
            hasActiveRequests = active,
            timeSource = testScheduler.timeSource,
        )
        backgroundScope.launch { source.updates().collect { dtos -> received += dtos } }

        runCurrent()

        assertEquals(listOf<SyncStatus>(SyncStatus.Running), statusDuringCall)
        assertEquals(SyncStatus.Idle, source.status.value)
    }
}
