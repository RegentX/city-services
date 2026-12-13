package ru.course.cityservices.data

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.dto.AuthDto
import ru.course.cityservices.network.dto.CreateRequestDto
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.network.dto.ServiceDto
import ru.course.cityservices.storage.NotificationDao
import ru.course.cityservices.storage.NotificationEntity
import ru.course.cityservices.storage.RequestDao
import ru.course.cityservices.storage.RequestEntity
import ru.course.cityservices.storage.SessionStorage
import ru.course.cityservices.storage.TransactionRunner
import java.io.IOException

// Фейковые реализации DAO, CityApi и хранилища сеанса для JVM-тестов слоя данных.
// Фейки DAO повторяют SQL-запросы из раздела 6.2 обычными операциями над списком

internal class FakeRequestDao : RequestDao {

    val rows = MutableStateFlow<List<RequestEntity>>(value = emptyList())

    override fun observeForUser(userId: Long): Flow<List<RequestEntity>> =
        rows.map { list -> list.filter { row -> row.userId == userId }.sortedByDescending { row -> row.createdAt } }

    override suspend fun listForUser(userId: Long): List<RequestEntity> =
        rows.value.filter { row -> row.userId == userId }

    override suspend fun pendingForUser(userId: Long): List<RequestEntity> =
        rows.value.filter { row -> row.userId == userId && row.delivery == "PENDING" }.sortedBy { row -> row.createdAt }

    override suspend fun insert(entity: RequestEntity) {
        check(rows.value.none { row -> row.id == entity.id }) { "дубль первичного ключа ${entity.id}" }
        rows.value += entity
    }

    override suspend fun updateDelivery(id: String, serverId: Long?, delivery: String, reason: String?) {
        update(id = id) { row -> row.copy(serverId = serverId, delivery = delivery, rejectReason = reason) }
    }

    override suspend fun updateStatus(id: String, status: String) {
        update(id = id) { row -> row.copy(status = status) }
    }

    override suspend fun insertFromServer(entity: RequestEntity) {
        if (rows.value.none { row -> row.id == entity.id }) {
            rows.value += entity
        }
    }

    private fun update(id: String, change: (RequestEntity) -> RequestEntity) {
        rows.value = rows.value.map { row -> if (row.id == id) change(row) else row }
    }
}

internal class FakeNotificationDao : NotificationDao {

    val rows = MutableStateFlow<List<NotificationEntity>>(value = emptyList())

    private var nextId = 1L

    override fun observeForUser(userId: Long): Flow<List<NotificationEntity>> =
        rows.map { list -> list.filter { row -> row.userId == userId }.sortedByDescending { row -> row.createdAt } }

    override fun unreadCount(userId: Long): Flow<Int> =
        rows.map { list -> list.count { row -> row.userId == userId && !row.isRead } }

    override suspend fun insert(entity: NotificationEntity) {
        val duplicate = rows.value.any { row -> row.requestId == entity.requestId && row.toStatus == entity.toStatus }
        if (!duplicate) {
            rows.value += entity.copy(id = nextId++)
        }
    }

    override suspend fun markRead(id: Long, userId: Long) {
        rows.value = rows.value.map { row -> if (row.id == id && row.userId == userId) row.copy(isRead = true) else row }
    }
}

/** CityApi с заданными ответами; ошибка задаётся исключением. */
internal class FakeCityApi : CityApi {

    var loginResult: () -> AuthDto = { AuthDto(success = true, userId = 1L, displayName = "RUT MIIT") }

    var servicesResult: () -> List<ServiceDto> = { emptyList() }

    var requestsResult: (Long) -> List<RequestDto> = { emptyList() }

    var createResult: (CreateRequestDto) -> RequestDto = { error("createRequest не настроен") }

    override suspend fun login(username: String, password: String): AuthDto = loginResult()

    override suspend fun getServices(): List<ServiceDto> = servicesResult()

    override suspend fun getRequests(userId: Long): List<RequestDto> = requestsResult(userId)

    override suspend fun createRequest(body: CreateRequestDto): RequestDto = createResult(body)
}

internal class FakeSessionStorage(initial: Session? = null) : SessionStorage {

    override val session = MutableStateFlow(value = initial)

    /** Ошибка записи, как у DataStore при сбое диска. */
    var saveError: IOException? = null

    override suspend fun save(session: Session) {
        saveError?.let { error -> throw error }
        this.session.value = session
    }

    override suspend fun clear() {
        session.value = null
    }
}

class FakeAnalytics : Analytics {

    val events = mutableListOf<AnalyticsEvent>()

    override fun track(event: AnalyticsEvent) {
        events += event
    }
}

/**
 * Транзакция без базы: блок выполняется как есть, счётчик показывает число транзакций.
 * failNext – исключение для следующей транзакции (как ошибка SQLite), затем транзакции снова работают
 */
internal class FakeTransactionRunner : TransactionRunner {

    var transactions = 0

    var failNext: Exception? = null

    override suspend fun <T> inTransaction(block: suspend () -> T): T {
        transactions++
        failNext?.let { error ->
            failNext = null
            throw error
        }

        return block()
    }
}
