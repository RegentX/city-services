package ru.course.cityservices.data.sync

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.data.FakeAnalytics
import ru.course.cityservices.data.FakeNotificationDao
import ru.course.cityservices.data.FakeRequestDao
import ru.course.cityservices.data.FakeTransactionRunner
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.ErrorSource
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.FakeApi
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.storage.NotificationEntity
import ru.course.cityservices.storage.RequestEntity
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

@OptIn(ExperimentalCoroutinesApi::class)
class RequestSyncImplTest {

    private val requestDao = FakeRequestDao()
    private val notificationDao = FakeNotificationDao()
    private val transactions = FakeTransactionRunner()
    private val analytics = FakeAnalytics()
    private val source = FakeUpdatesSource()

    private val now = Instant.fromEpochMilliseconds(epochMilliseconds = 5_000L)

    private fun sync(userId: Long = 1L) = RequestSyncImpl(
        userId = UserId(value = userId),
        source = source,
        requestDao = requestDao,
        notificationDao = notificationDao,
        transactions = transactions,
        analytics = analytics,
        clock = object : Clock {
            override fun now(): Instant = now
        },
    )

    private fun local(id: String, status: String, delivery: String = "DELIVERED", userId: Long = 1L) = RequestEntity(
        id = id,
        serverId = 10L,
        userId = userId,
        serviceId = 1L,
        comment = "Снег не убран",
        address = "ул. Ленина, 12",
        createdAt = 1L,
        status = status,
        delivery = delivery,
        rejectReason = null,
    )

    private fun dto(id: Long, status: String, clientRequestId: String? = null, userId: Long = 1L) = RequestDto(
        id = id,
        clientRequestId = clientRequestId,
        userId = userId,
        serviceId = 1L,
        status = status,
        comment = "Снег не убран",
        address = "ул. Ленина, 12",
        createdAt = 1L,
    )

    private fun row(id: String) = requestDao.rows.value.single { row -> row.id == id }

    @Test
    fun `два опроса демо-заявок двух пользователей дают 4 строки, а не 8`() = runTest {
        val server = FakeApi(random = Random(seed = 0))

        repeat(times = 2) {
            sync(userId = 1L).apply(dtos = server.getRequests(userId = 1L))
            sync(userId = 2L).apply(dtos = server.getRequests(userId = 2L))
        }

        assertEquals(4, requestDao.rows.value.size)
        assertTrue(requestDao.rows.value.all { row -> row.id.startsWith(prefix = "server-") })
        assertEquals(listOf(1L, 1L, 1L, 2L), requestDao.rows.value.map { row -> row.userId }.sorted())
    }

    @Test
    fun `своя заявка находится по clientRequestId и не дублируется`() = runTest {
        requestDao.rows.value = listOf(local(id = "uuid-a", status = "CREATED", delivery = "PENDING"))

        sync().apply(dtos = listOf(dto(id = 100_001L, status = "ACCEPTED", clientRequestId = "uuid-a")))

        assertEquals(1, requestDao.rows.value.size)
        assertEquals("ACCEPTED", row(id = "uuid-a").status)
        // Доставку пишет только OutboxSender
        assertEquals("PENDING", row(id = "uuid-a").delivery)
        assertEquals("uuid-a", notificationDao.rows.value.single().requestId)
    }

    @Test
    fun `новая серверная заявка вставляется без уведомления`() = runTest {
        sync().apply(dtos = listOf(dto(id = 7L, status = "IN_PROGRESS")))

        val inserted = row(id = "server-7")
        assertEquals(7L, inserted.serverId)
        assertEquals("IN_PROGRESS", inserted.status)
        assertEquals("DELIVERED", inserted.delivery)
        assertTrue(notificationDao.rows.value.isEmpty())
    }

    @Test
    fun `переход вперёд на шаг - статус и одно уведомление`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "ACCEPTED"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "IN_PROGRESS")))

        assertEquals("IN_PROGRESS", row(id = "server-1").status)
        val notification = notificationDao.rows.value.single()
        assertEquals("ACCEPTED", notification.fromStatus)
        assertEquals("IN_PROGRESS", notification.toStatus)
        assertEquals(1L, notification.userId)
        assertEquals(5_000L, notification.createdAt)
        assertEquals(
            listOf(AnalyticsEvent.StatusChanged(id = RequestId(value = "server-1"), to = RequestStatus.IN_PROGRESS)),
            analytics.events,
        )
        assertEquals(1, transactions.transactions)
    }

    @Test
    fun `переход через шаг - одно уведомление от старого статуса к новому`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "IN_PROGRESS")))

        assertEquals("IN_PROGRESS", row(id = "server-1").status)
        val notification = notificationDao.rows.value.single()
        assertEquals("CREATED", notification.fromStatus)
        assertEquals("IN_PROGRESS", notification.toStatus)
    }

    @Test
    fun `переход назад - статус не меняется, только ContractViolation`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "DONE"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))

        assertEquals("DONE", row(id = "server-1").status)
        assertTrue(notificationDao.rows.value.isEmpty())
        // StatusChanged нет: статус не изменился
        assertEquals(listOf(AnalyticsEvent.ContractViolation(field = "status", value = "DONE->ACCEPTED")), analytics.events)
    }

    @Test
    fun `после ошибочного шага назад следующий шаг вперёд считается от сохранённого статуса`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        val sync = sync()
        sync.apply(dtos = listOf(dto(id = 1L, status = "IN_PROGRESS")))

        sync.apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))
        sync.apply(dtos = listOf(dto(id = 1L, status = "DONE")))

        assertEquals("DONE", row(id = "server-1").status)
        assertEquals(
            listOf("CREATED" to "IN_PROGRESS", "IN_PROGRESS" to "DONE"),
            notificationDao.rows.value.map { row -> row.fromStatus to row.toStatus },
        )
    }

    @Test
    fun `нечитаемый локальный статус - статус с сервера без уведомления`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "BROKEN"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))

        assertEquals("ACCEPTED", row(id = "server-1").status)
        assertTrue(notificationDao.rows.value.isEmpty())
        assertEquals(
            listOf(AnalyticsEvent.StatusChanged(id = RequestId(value = "server-1"), to = RequestStatus.ACCEPTED)),
            analytics.events,
        )
    }

    @Test
    fun `серверная заявка с clientRequestId без локальной строки вставляется с этим ключом`() = runTest {
        // Заявку отправили с другого устройства того же пользователя
        sync().apply(dtos = listOf(dto(id = 9L, status = "ACCEPTED", clientRequestId = "uuid-z")))

        val inserted = row(id = "uuid-z")
        assertEquals(9L, inserted.serverId)
        assertEquals("ACCEPTED", inserted.status)
        assertEquals("DELIVERED", inserted.delivery)
        assertTrue(notificationDao.rows.value.isEmpty())
    }

    @Test
    fun `неизвестный статус - без изменений и ContractViolation`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "ACCEPTED"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "CANCELLED"), dto(id = 2L, status = "LOST")))

        assertEquals(listOf(local(id = "server-1", status = "ACCEPTED")), requestDao.rows.value)
        assertTrue(notificationDao.rows.value.isEmpty())
        assertEquals(
            listOf(
                AnalyticsEvent.ContractViolation(field = "status", value = "CANCELLED"),
                AnalyticsEvent.ContractViolation(field = "status", value = "LOST"),
            ),
            analytics.events,
        )
    }

    @Test
    fun `тот же статус - ничего не пишется`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "ACCEPTED"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))

        assertTrue(notificationDao.rows.value.isEmpty())
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `повторное применение того же перехода не создаёт второе уведомление`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        val response = listOf(dto(id = 1L, status = "ACCEPTED"))
        val sync = sync()

        sync.apply(dtos = response)
        sync.apply(dtos = response)

        assertEquals(1, notificationDao.rows.value.size)
    }

    @Test
    fun `уведомление о переходе уже есть, а статус старый - второго уведомления нет`() = runTest {
        // Например, статус откатили вручную или уведомление записал прошлый сеанс: защищает
        // уникальный индекс (requestId, toStatus). Сам индекс Room проверяет RoomDaoTest
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        notificationDao.insert(
            entity = NotificationEntity(
                userId = 1L,
                requestId = "server-1",
                fromStatus = "CREATED",
                toStatus = "ACCEPTED",
                createdAt = 1L,
            ),
        )

        sync().apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))

        assertEquals("ACCEPTED", row(id = "server-1").status)
        assertEquals(1, notificationDao.rows.value.size)
        assertEquals(1L, notificationDao.rows.value.single().createdAt)
    }

    @Test
    fun `локальная заявка, которой нет в ответе, не удаляется`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "ACCEPTED"), local(id = "uuid-b", status = "CREATED"))

        sync().apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))

        assertEquals(setOf("server-1", "uuid-b"), requestDao.rows.value.map { row -> row.id }.toSet())
    }

    @Test
    fun `заявки другого пользователя в ответе не записываются`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED", userId = 2L))

        sync(userId = 1L).apply(dtos = listOf(dto(id = 1L, status = "ACCEPTED", userId = 2L), dto(id = 3L, status = "DONE", userId = 2L)))

        assertEquals(listOf(local(id = "server-1", status = "CREATED", userId = 2L)), requestDao.rows.value)
        assertTrue(notificationDao.rows.value.isEmpty())
    }

    @Test
    fun `start применяет ответы источника, refreshNow и status берутся из источника`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        val sync = sync()
        sync.start(scope = backgroundScope)
        runCurrent()

        source.emit(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))
        runCurrent()
        sync.refreshNow()

        assertEquals("ACCEPTED", row(id = "server-1").status)
        assertEquals(1, source.refreshes)
        assertEquals(source.status, sync.status)
    }

    @Test
    fun `ошибка применения ответа не останавливает синхронизацию`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        val sync = sync()
        sync.start(scope = backgroundScope)
        runCurrent()
        transactions.failNext = IllegalStateException("database is locked")

        source.emit(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))
        runCurrent()

        assertEquals("CREATED", row(id = "server-1").status)
        assertEquals(
            listOf(AnalyticsEvent.UnexpectedError(source = ErrorSource.SYNC_APPLY, reason = "java.lang.IllegalStateException: database is locked")),
            analytics.events,
        )

        source.emit(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))
        runCurrent()

        assertEquals("ACCEPTED", row(id = "server-1").status)
    }

    @Test
    fun `ошибка источника перезапускает его после паузы`() = runTest {
        requestDao.rows.value = listOf(local(id = "server-1", status = "CREATED"))
        source.failNextCollect = IllegalStateException("lifecycle")
        val sync = sync()
        sync.start(scope = backgroundScope)
        runCurrent()

        assertEquals(
            listOf(AnalyticsEvent.UnexpectedError(source = ErrorSource.SYNC_UPDATES, reason = "java.lang.IllegalStateException: lifecycle")),
            analytics.events,
        )
        assertEquals(1, source.collects)

        advanceTimeBy(delayTime = 30.seconds)
        runCurrent()
        source.emit(dtos = listOf(dto(id = 1L, status = "ACCEPTED")))
        runCurrent()

        assertEquals(2, source.collects)
        assertEquals("ACCEPTED", row(id = "server-1").status)
    }
}

private class FakeUpdatesSource : RequestUpdatesSource {

    private val shared = MutableSharedFlow<List<RequestDto>>()

    var refreshes = 0

    /** Число подписок на updates(). */
    var collects = 0

    /** Исключение для следующей подписки на updates(): источник падает сразу. */
    var failNextCollect: Exception? = null

    override val status: StateFlow<SyncStatus> = MutableStateFlow(value = SyncStatus.Idle)

    override fun updates(): Flow<List<RequestDto>> = flow {
        collects++
        failNextCollect?.let { error ->
            failNextCollect = null
            throw error
        }
        emitAll(flow = shared)
    }

    override fun refreshNow() {
        refreshes++
    }

    suspend fun emit(dtos: List<RequestDto>) {
        shared.emit(value = dtos)
    }
}
