package ru.course.cityservices.storage

import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

// Настоящие SQL-запросы, индексы и транзакции Room на базе в памяти (Robolectric).
// Фейки DAO в остальных тестах повторяют поведение, которое проверяется здесь
@RunWith(RobolectricTestRunner::class)
class RoomDaoTest {

    private lateinit var database: AppDatabase

    private val requests get() = database.requestDao()

    private val notifications get() = database.notificationDao()

    @Before
    fun setUp() {
        database = Room.inMemoryDatabaseBuilder(context = RuntimeEnvironment.getApplication(), klass = AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun request(id: String, userId: Long = 1L, createdAt: Long = 1L, delivery: String = "PENDING", status: String = "CREATED") =
        RequestEntity(
            id = id,
            serverId = null,
            userId = userId,
            serviceId = 1L,
            comment = "Снег не убран",
            address = "ул. Ленина, 12",
            createdAt = createdAt,
            status = status,
            delivery = delivery,
            rejectReason = null,
        )

    private fun notification(requestId: String, toStatus: String = "ACCEPTED", userId: Long = 1L) = NotificationEntity(
        userId = userId,
        requestId = requestId,
        fromStatus = "CREATED",
        toStatus = toStatus,
        createdAt = 1L,
    )

    @Test
    fun `заявки читаются только своего пользователя, новые сверху`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "a", userId = 1L, createdAt = 1L))
        requests.insert(entity = request(id = "b", userId = 2L, createdAt = 2L))
        requests.insert(entity = request(id = "c", userId = 1L, createdAt = 3L))

        assertEquals(listOf("c", "a"), requests.observeForUser(userId = 1L).first().map { row -> row.id })
        assertEquals(setOf("a", "c"), requests.listForUser(userId = 1L).map { row -> row.id }.toSet())
        assertEquals(listOf("b"), requests.observeForUser(userId = 2L).first().map { row -> row.id })
    }

    @Test
    fun `очередь отправки - только PENDING своего пользователя, старые первыми`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "late", createdAt = 5L))
        requests.insert(entity = request(id = "early", createdAt = 1L))
        requests.insert(entity = request(id = "sent", createdAt = 0L, delivery = "DELIVERED"))
        requests.insert(entity = request(id = "other", userId = 2L, createdAt = 0L))

        assertEquals(listOf("early", "late"), requests.pendingForUser(userId = 1L).map { row -> row.id })
    }

    @Test
    fun `insertFromServer не перезаписывает существующую строку`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "server-7", status = "CREATED"))

        requests.insertFromServer(entity = request(id = "server-7", status = "DONE", delivery = "DELIVERED"))

        val row = requests.listForUser(userId = 1L).single()
        assertEquals("CREATED", row.status)
        assertEquals("PENDING", row.delivery)
    }

    @Test
    fun `уникальный индекс отбрасывает второе уведомление о том же переходе`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "a"))

        notifications.insert(entity = notification(requestId = "a", toStatus = "ACCEPTED"))
        notifications.insert(entity = notification(requestId = "a", toStatus = "ACCEPTED"))
        notifications.insert(entity = notification(requestId = "a", toStatus = "IN_PROGRESS"))

        assertEquals(
            listOf("ACCEPTED", "IN_PROGRESS"),
            notifications.observeForUser(userId = 1L).first().map { row -> row.toStatus }.sorted(),
        )
    }

    @Test
    fun `отметка о прочтении и счётчик учитывают пользователя`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "a"))
        requests.insert(entity = request(id = "b", userId = 2L))
        notifications.insert(entity = notification(requestId = "a"))
        notifications.insert(entity = notification(requestId = "b", userId = 2L))
        val mine = notifications.observeForUser(userId = 1L).first().single()
        val foreign = notifications.observeForUser(userId = 2L).first().single()

        // Чужой пользователь не отмечает моё уведомление
        notifications.markRead(id = mine.id, userId = 2L)
        assertEquals(1, notifications.unreadCount(userId = 1L).first())

        notifications.markRead(id = mine.id, userId = 1L)
        assertEquals(0, notifications.unreadCount(userId = 1L).first())
        assertEquals(1, notifications.unreadCount(userId = 2L).first())
        assertEquals(false, notifications.observeForUser(userId = 2L).first().single { row -> row.id == foreign.id }.isRead)
    }

    @Test
    fun `удаление заявки удаляет её уведомления, уведомление без заявки не вставляется`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "a"))
        notifications.insert(entity = notification(requestId = "a"))

        database.openHelper.writableDatabase.execSQL("DELETE FROM requests WHERE id = 'a'")

        assertTrue(notifications.observeForUser(userId = 1L).first().isEmpty())
        assertThrows(SQLiteConstraintException::class.java) {
            runBlocking { notifications.insert(entity = notification(requestId = "missing")) }
        }
    }

    @Test
    fun `транзакция откатывает все изменения при ошибке`() = runBlocking<Unit> {
        requests.insert(entity = request(id = "a"))
        val runner = RoomTransactionRunner(database = database)

        assertThrows(IllegalStateException::class.java) {
            runBlocking {
                runner.inTransaction {
                    requests.updateStatus(id = "a", status = "ACCEPTED")
                    notifications.insert(entity = notification(requestId = "a"))
                    error("сбой посреди транзакции")
                }
            }
        }

        assertEquals("CREATED", requests.listForUser(userId = 1L).single().status)
        assertTrue(notifications.observeForUser(userId = 1L).first().isEmpty())
    }
}
