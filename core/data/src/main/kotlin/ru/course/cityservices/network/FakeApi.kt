package ru.course.cityservices.network

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import ru.course.cityservices.network.dto.ApiError
import ru.course.cityservices.network.dto.AuthDto
import ru.course.cityservices.network.dto.CreateRequestDto
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.network.dto.ServiceDto
import java.io.IOException
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.milliseconds

// Фейковый «сервер». Симулирует задержки, периодические сбои и «жизнь» заявок
// на стороне сервера (статусы меняются сами)
//
// Сбои детерминированы: у каждого метода свой счётчик вызовов,
// поэтому вызов одного метода не сдвигает сбои другого:
//   - каждый CREATE_FAILURE_EVERY-й (5-й) вызов createRequest: «сервер обработал запрос, но ответ не дошёл»
//     (заявка регистрируется на сервере, клиент получает IOException);
//   - каждый SERVICES_FAILURE_EVERY-й (7-й) вызов getServices падает;
//   - каждый LOGIN_FAILURE_EVERY-й (11-й) вызов login возвращает код ошибки UNAVAILABLE;
//   - каждый REQUESTS_FAILURE_EVERY-й (13-й) вызов getRequests падает.
//
// Договорённость с сервером (раздел 6.3 документа этапа 3):
//   - createRequest идемпотентен по clientRequestId: повтор возвращает существующую заявку;
//   - адрес без цифры (нет номера дома) отклоняется ошибкой ApiError.Rejected;
//   - вход при отказе возвращает код ошибки (INVALID_CREDENTIALS, UNAVAILABLE), а не текст.
//
// Методы вызываются одновременно из разных потоков (OutboxWorker и опрос статусов),
// поэтому всё состояние «сервера» меняется только под lock. Задержка сети – вне lock
internal class FakeApi(private val random: Random = Random.Default) : CityApi {

    private val lock = Mutex()

    private var loginCalls = 0
    private var servicesCalls = 0
    private var requestsCalls = 0
    private var createCalls = 0

    private data class DemoUser(val id: Long, val displayName: String, val password: String)

    // Демо-доступ "RUT" показывает экран входа (DEMO_USERNAME, DEMO_PASSWORD в :feature:auth)
    private val users = mapOf(
        "RUT" to DemoUser(id = 1L, displayName = "RUT MIIT", password = "RUT"),
        "user2" to DemoUser(id = 2L, displayName = "Второй пользователь", password = "user2"),
    )

    private val services = listOf(
        ServiceDto(
            id = 1L,
            title = "Уборка снега",
            description = "Сообщить о необходимости расчистки снега.",
            category = "Дороги"
        ),
        ServiceDto(
            id = 2L,
            title = "Освещение",
            description = "Сообщить о неисправном уличном фонаре.",
            category = "Дворы"
        ),
        ServiceDto(
            id = 3L,
            title = "Дорожное покрытие",
            description = "Сообщить о ямах и повреждениях дороги.",
            category = "Дороги"
        ),
        ServiceDto(
            id = 4L,
            title = "Вывоз мусора",
            description = "Сообщить о переполненном контейнере.",
            category = "Дворы"
        ),
        ServiceDto(
            id = 5L,
            title = "Водоснабжение",
            description = "Сообщить об утечке или отключении воды.",
            category = "Коммуникации"
        ),
        ServiceDto(
            id = 6L,
            title = "Благоустройство",
            description = "Предложить улучшение двора или парка.",
            category = "Дворы"
        ),
        ServiceDto(
            id = 7L,
            title = "Парковки",
            description = "Сообщить о нарушении правил парковки или разметки.",
            category = "Транспорт"
        ),
        ServiceDto(
            id = 8L,
            title = "Зелёные насаждения",
            description = "Сообщить о повреждённом дереве или клумбе.",
            category = "Дворы"
        )
    )

    // Состояние сервера. Идентификаторы выдаёт сервер (100001, 100002, ...).
    // Заявки хранятся по id, чтобы смена статуса не меняла порядок
    private val serverRequests = mutableListOf<RequestDto>()
    private val idByClientRequestId = mutableMapOf<String, Long>()
    private var nextServerId = 100_001L

    init {
        seedDemoRequests()
    }

    private fun seedDemoRequests() {
        val now = Clock.System.now()

        serverRequests += demoRequest(
            userId = 1L,
            serviceId = 1L,
            status = IN_PROGRESS,
            comment = "Пункт у дома 12 не расчищен третий день.",
            address = "ул. Ленина, 12",
            createdAt = (now - 3.days).toEpochMilliseconds()
        )
        serverRequests += demoRequest(
            userId = 1L,
            serviceId = 2L,
            status = DONE,
            comment = "Фонарь у подъезда не горит с пятницы.",
            address = "ул. Ленина, 12",
            createdAt = (now - 6.days).toEpochMilliseconds()
        )
        serverRequests += demoRequest(
            userId = 1L,
            serviceId = 4L,
            status = ACCEPTED,
            comment = "Контейнер во дворе переполнен.",
            address = "пр. Мира, 4",
            createdAt = (now - 1.days).toEpochMilliseconds()
        )
        serverRequests += demoRequest(
            userId = 2L,
            serviceId = 3L,
            status = CREATED,
            comment = "Яма на выезде со двора, примерно 40 см.",
            address = "ул. Садовая, 3",
            createdAt = (now - 5.days).toEpochMilliseconds()
        )
    }

    private fun demoRequest(
        userId: Long,
        serviceId: Long,
        status: String,
        comment: String,
        address: String,
        createdAt: Long,
    ) = RequestDto(
        id = nextServerId++,
        clientRequestId = null,
        userId = userId,
        serviceId = serviceId,
        status = status,
        comment = comment,
        address = address,
        createdAt = createdAt,
    )

    override suspend fun login(username: String, password: String): AuthDto {
        delay(duration = LOGIN_DELAY.milliseconds)
        val call = lock.withLock { ++loginCalls }

        if (call % LOGIN_FAILURE_EVERY == 0) {
            return failedLogin(errorCode = AuthDto.UNAVAILABLE)
        }

        val user = users[username.trim()]
        if (user == null || user.password != password) {
            return failedLogin(errorCode = AuthDto.INVALID_CREDENTIALS)
        }

        return AuthDto(success = true, userId = user.id, displayName = user.displayName)
    }

    private fun failedLogin(errorCode: String) =
        AuthDto(success = false, userId = -1L, displayName = "", errorCode = errorCode)

    override suspend fun getServices(): List<ServiceDto> {
        delay(duration = CATALOG_DELAY.milliseconds)
        val call = lock.withLock { ++servicesCalls }

        if (call % SERVICES_FAILURE_EVERY == 0) {
            throw IOException("Сеть недоступна")
        }

        return services
    }

    override suspend fun getRequests(userId: Long): List<RequestDto> {
        delay(duration = REQUESTS_DELAY.milliseconds)

        return lock.withLock {
            val call = ++requestsCalls
            if (call % REQUESTS_FAILURE_EVERY == 0) {
                throw IOException("Сеть недоступна")
            }

            advanceStatuses()
            serverRequests.filter { request -> request.userId == userId }
        }
    }

    override suspend fun createRequest(body: CreateRequestDto): RequestDto {
        delay(duration = CREATE_DELAY.milliseconds)

        return lock.withLock {
            val call = ++createCalls

            // Сервер сначала обрабатывает запрос, затем ответ может потеряться.
            // Повтор с тем же ключом находит уже созданную заявку и не создаёт новую
            val result = runCatching { findOrCreate(body = body) }

            if (call % CREATE_FAILURE_EVERY == 0) {
                throw IOException("Тайм-аут запроса")
            }

            result.getOrThrow()
        }
    }

    private fun findOrCreate(body: CreateRequestDto): RequestDto {
        val existingId = idByClientRequestId[body.clientRequestId]
        if (existingId != null) {
            return serverRequests.first { request -> request.id == existingId }
        }

        if (body.address.none { char -> char.isDigit() }) {
            throw ApiError.Rejected(reason = "Адрес не найден: укажите номер дома")
        }

        val created = RequestDto(
            id = nextServerId++,
            clientRequestId = body.clientRequestId,
            userId = body.userId,
            serviceId = body.serviceId,
            status = CREATED,
            comment = body.comment,
            address = body.address,
            createdAt = Clock.System.now().toEpochMilliseconds(),
        )
        serverRequests += created
        idByClientRequestId[body.clientRequestId] = created.id

        return created
    }

    // Имитация жизни на сервере - часть заявок переходит в следующий статус
    private fun advanceStatuses() {
        val order = listOf(CREATED, ACCEPTED, IN_PROGRESS, DONE)

        for (i in serverRequests.indices) {
            val current = serverRequests[i]
            val index = order.indexOf(current.status)
            if (index in 0 until order.lastIndex && random.nextFloat() < ADVANCE_PROBABILITY) {
                serverRequests[i] = current.copy(status = order[index + 1])
            }
        }
    }

    companion object {

        const val LOGIN_DELAY = 700L

        const val CATALOG_DELAY = 800L

        const val REQUESTS_DELAY = 600L

        const val CREATE_DELAY = 900L

        const val ADVANCE_PROBABILITY = 0.35f

        // Периоды сбоев: каждый N-й вызов метода завершается ошибкой
        const val LOGIN_FAILURE_EVERY = 11

        const val SERVICES_FAILURE_EVERY = 7

        const val REQUESTS_FAILURE_EVERY = 13

        const val CREATE_FAILURE_EVERY = 5

        // Строки статусов, которые присылает сервер
        const val CREATED = "CREATED"

        const val ACCEPTED = "ACCEPTED"

        const val IN_PROGRESS = "IN_PROGRESS"

        const val DONE = "DONE"
    }
}
