package ru.course.cityservices.data.outbox

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.data.FakeAnalytics
import ru.course.cityservices.data.FakeCityApi
import ru.course.cityservices.data.FakeRequestDao
import ru.course.cityservices.data.FakeSessionStorage
import ru.course.cityservices.data.SessionRepositoryImpl
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.FakeApi
import ru.course.cityservices.network.dto.ApiError
import ru.course.cityservices.network.dto.CreateRequestDto
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.storage.RequestEntity
import java.io.IOException
import kotlin.random.Random

class OutboxSenderTest {

    private val dao = FakeRequestDao()
    private val api = FakeCityApi()
    private val sent = mutableListOf<CreateRequestDto>()
    private val analytics = FakeAnalytics()
    private var nextServerId = 100_001L

    private val user1 = Session(userId = UserId(value = 1L), username = "RUT", displayName = "RUT MIIT")

    private fun sender(session: Session? = user1, cityApi: CityApi = api) = OutboxSender(
        api = cityApi,
        dao = dao,
        sessions = SessionRepositoryImpl(
            api = cityApi,
            storage = FakeSessionStorage(initial = session),
            analytics = FakeAnalytics(),
        ),
        analytics = analytics,
    )

    private fun pending(id: String, userId: Long = 1L, createdAt: Long = 1L, address: String = "ул. Ленина, 12") =
        RequestEntity(
            id = id,
            serverId = null,
            userId = userId,
            serviceId = 1L,
            comment = "Снег не убран",
            address = address,
            createdAt = createdAt,
            status = "CREATED",
            delivery = "PENDING",
            rejectReason = null,
        )

    private fun accepted(body: CreateRequestDto) = RequestDto(
        id = nextServerId++,
        clientRequestId = body.clientRequestId,
        userId = body.userId,
        serviceId = body.serviceId,
        status = "CREATED",
        comment = body.comment,
        address = body.address,
        createdAt = 1L,
    )

    private fun row(id: String) = dao.rows.value.single { row -> row.id == id }

    @Test
    fun `успех записывает serverId и DELIVERED`() = runTest {
        dao.rows.value = listOf(pending(id = "a"))
        api.createResult = { body -> sent += body; accepted(body = body) }

        val result = sender().sendAll()

        assertEquals(OutboxResult.DONE, result)
        assertEquals("DELIVERED", row(id = "a").delivery)
        assertEquals(100_001L, row(id = "a").serverId)
        assertNull(row(id = "a").rejectReason)
        assertEquals("a", sent.single().clientRequestId)
        assertEquals(listOf(AnalyticsEvent.RequestDelivered(id = RequestId(value = "a"))), analytics.events)
    }

    @Test
    fun `отправляет очередь по одной, пока она не опустеет`() = runTest {
        dao.rows.value = listOf(pending(id = "a", createdAt = 1L), pending(id = "b", createdAt = 2L))
        api.createResult = { body ->
            sent += body
            // Заявка, добавленная во время отправки, попадает в тот же проход
            if (body.clientRequestId == "a") {
                dao.rows.value += pending(id = "c", createdAt = 3L)
            }
            accepted(body = body)
        }

        val result = sender().sendAll()

        assertEquals(OutboxResult.DONE, result)
        assertEquals(listOf("a", "b", "c"), sent.map { body -> body.clientRequestId })
        assertEquals(listOf("DELIVERED"), dao.rows.value.map { row -> row.delivery }.distinct())
    }

    @Test
    fun `потерянный ответ и повтор - одна заявка на сервере и одна строка в базе (П1)`() = runTest {
        val server = FakeApi(random = Random(seed = 0))
        // Четыре вызова другого пользователя: пятый вызов createRequest теряет ответ
        repeat(times = 4) { index ->
            server.createRequest(
                body = CreateRequestDto(
                    clientRequestId = "other-$index",
                    userId = 99L,
                    serviceId = 1L,
                    comment = "Комментарий",
                    address = "ул. Садовая, 3",
                ),
            )
        }
        dao.rows.value = listOf(pending(id = "a"))

        val first = sender(cityApi = server).sendAll()

        assertEquals(OutboxResult.RETRY, first)
        assertEquals("PENDING", row(id = "a").delivery)

        val second = sender(cityApi = server).sendAll()

        assertEquals(OutboxResult.DONE, second)
        assertEquals(1, dao.rows.value.size)
        assertEquals("DELIVERED", row(id = "a").delivery)
        val onServer = server.getRequests(userId = 1L).filter { request -> request.clientRequestId == "a" }
        assertEquals(1, onServer.size)
        assertEquals(onServer.single().id, row(id = "a").serverId)
    }

    @Test
    fun `отказ адреса записывает REJECTED и причину`() = runTest {
        dao.rows.value = listOf(pending(id = "a", address = "ул. Ленина"), pending(id = "b", createdAt = 2L))
        api.createResult = { body ->
            if (body.address.none { char -> char.isDigit() }) {
                throw ApiError.Rejected(reason = "Адрес не найден: укажите номер дома")
            }
            accepted(body = body)
        }

        val result = sender().sendAll()

        assertEquals(OutboxResult.DONE, result)
        assertEquals("REJECTED", row(id = "a").delivery)
        assertEquals("Адрес не найден: укажите номер дома", row(id = "a").rejectReason)
        assertNull(row(id = "a").serverId)
        assertEquals("DELIVERED", row(id = "b").delivery)
        assertEquals(
            listOf(
                AnalyticsEvent.RequestRejected(id = RequestId(value = "a")),
                AnalyticsEvent.RequestDelivered(id = RequestId(value = "b")),
            ),
            analytics.events,
        )
    }

    @Test
    fun `сетевая ошибка оставляет заявку PENDING и просит повторить`() = runTest {
        dao.rows.value = listOf(pending(id = "a", createdAt = 1L), pending(id = "b", createdAt = 2L))
        api.createResult = { body -> sent += body; throw IOException("Сеть недоступна") }

        val result = sender().sendAll()

        assertEquals(OutboxResult.RETRY, result)
        assertEquals(listOf("PENDING"), dao.rows.value.map { row -> row.delivery }.distinct())
        assertEquals(listOf(null), dao.rows.value.map { row -> row.serverId }.distinct())
        // После сбоя проход останавливается: следующие заявки ждут повтора задачи
        assertEquals(listOf("a"), sent.map { body -> body.clientRequestId })
        assertTrue(analytics.events.isEmpty())
    }

    @Test
    fun `исключение не из сети выходит из sendAll, заявка остаётся PENDING`() = runTest {
        dao.rows.value = listOf(pending(id = "a"))
        api.createResult = { throw IllegalStateException("ошибка программы") }

        // Задача WorkManager завершится с ошибкой; заявка уйдёт при следующей постановке задачи
        assertThrows(IllegalStateException::class.java) { runBlocking { sender().sendAll() } }
        assertEquals("PENDING", row(id = "a").delivery)
    }

    @Test
    fun `без сеанса ничего не отправляет`() = runTest {
        dao.rows.value = listOf(pending(id = "a"))
        api.createResult = { body -> sent += body; accepted(body = body) }

        val result = sender(session = null).sendAll()

        assertEquals(OutboxResult.DONE, result)
        assertEquals(emptyList<CreateRequestDto>(), sent)
        assertEquals("PENDING", row(id = "a").delivery)
    }

    @Test
    fun `чужие заявки не отправляются`() = runTest {
        dao.rows.value = listOf(pending(id = "mine", userId = 1L), pending(id = "other", userId = 2L))
        api.createResult = { body -> sent += body; accepted(body = body) }

        val result = sender().sendAll()

        assertEquals(OutboxResult.DONE, result)
        assertEquals(listOf("mine"), sent.map { body -> body.clientRequestId })
        assertEquals(listOf(1L), sent.map { body -> body.userId })
        assertEquals("DELIVERED", row(id = "mine").delivery)
        assertEquals("PENDING", row(id = "other").delivery)
    }
}
