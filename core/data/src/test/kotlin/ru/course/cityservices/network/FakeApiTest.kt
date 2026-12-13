package ru.course.cityservices.network

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import ru.course.cityservices.network.dto.ApiError
import ru.course.cityservices.network.dto.AuthDto
import ru.course.cityservices.network.dto.CreateRequestDto
import java.io.IOException

// Каждый тест создаёт свой FakeApi, поэтому тесты не зависят от порядка запуска.
// runTest использует виртуальное время: задержки FakeApi не замедляют набор
class FakeApiTest {

    private var nextKey = 1

    private fun body(
        clientRequestId: String = "key-${nextKey++}",
        userId: Long = 1L,
        comment: String = "Комментарий к заявке",
        address: String = "ул. Ленина, 12",
    ) = CreateRequestDto(
        clientRequestId = clientRequestId,
        userId = userId,
        serviceId = 1L,
        comment = comment,
        address = address,
    )

    private suspend fun FakeApi.create(comment: String) = createRequest(body = body(comment = comment))

    private suspend fun assertIoFailure(block: suspend () -> Unit) {
        try {
            block()
            fail("Ожидался IOException")
        } catch (expected: IOException) {
            // ожидаемо
        }
    }

    @Test
    fun `четыре заявки создаются, пятая падает с тайм-аутом`() = runTest {
        val api = FakeApi()

        repeat(times = 4) { i ->
            assertEquals(FakeApi.CREATED, api.create(comment = "Заявка ${i + 1}").status)
        }
        assertIoFailure { api.create(comment = "Пятая заявка") }
    }

    @Test
    fun `пятая заявка регистрируется на сервере, хотя ответ не дошёл`() = runTest {
        val api = FakeApi()
        val before = api.getRequests(userId = 1L).size

        repeat(times = 4) { i -> api.create(comment = "Заявка ${i + 1}") }
        assertIoFailure { api.create(comment = "Пятая заявка") }

        assertEquals(before + 5, api.getRequests(userId = 1L).size)
    }

    @Test
    fun `повтор с тем же ключом возвращает ту же заявку и не создаёт новую`() = runTest {
        val api = FakeApi()
        val before = api.getRequests(userId = 1L).size

        val first = api.createRequest(body = body(clientRequestId = "same"))
        val second = api.createRequest(body = body(clientRequestId = "same"))

        assertEquals(first.id, second.id)
        assertEquals("same", second.clientRequestId)
        assertEquals(before + 1, api.getRequests(userId = 1L).size)
    }

    @Test
    fun `потерянный ответ и повтор с тем же ключом дают одну заявку на сервере`() = runTest {
        val api = FakeApi()
        val before = api.getRequests(userId = 1L).size

        repeat(times = 4) { i -> api.create(comment = "Заявка ${i + 1}") }
        assertIoFailure { api.createRequest(body = body(clientRequestId = "lost")) }
        val retried = api.createRequest(body = body(clientRequestId = "lost"))

        val onServer = api.getRequests(userId = 1L)
        assertEquals(before + 5, onServer.size)
        assertEquals(1, onServer.count { request -> request.clientRequestId == "lost" })
        assertEquals(retried.id, onServer.single { request -> request.clientRequestId == "lost" }.id)
    }

    @Test
    fun `адрес без цифры отклоняется и заявка не создаётся`() = runTest {
        val api = FakeApi()
        val before = api.getRequests(userId = 1L).size

        try {
            api.createRequest(body = body(address = "ул. Ленина"))
            fail("Ожидался ApiError.Rejected")
        } catch (rejected: ApiError.Rejected) {
            assertTrue(rejected.reason.isNotBlank())
        }

        assertEquals(before, api.getRequests(userId = 1L).size)
    }

    @Test
    fun `демо-заявки приходят без clientRequestId и со статусами из договорённости`() = runTest {
        val known = setOf(FakeApi.CREATED, FakeApi.ACCEPTED, FakeApi.IN_PROGRESS, FakeApi.DONE)

        val requests = FakeApi().getRequests(userId = 1L)

        assertEquals(3, requests.size)
        requests.forEach { request ->
            assertNull(request.clientRequestId)
            assertTrue(request.status in known)
        }
    }

    @Test
    fun `каталог содержит восемь услуг`() = runTest {
        assertEquals(8, FakeApi().getServices().size)
    }

    @Test
    fun `вызовы каталога не сдвигают счётчик createRequest`() = runTest {
        val api = FakeApi()

        repeat(times = 6) { api.getServices() }
        repeat(times = 4) { i -> api.create(comment = "Заявка ${i + 1}") }

        assertIoFailure { api.create(comment = "Пятая заявка") }
    }

    @Test
    fun `сбой createRequest не сдвигает счётчик каталога`() = runTest {
        val api = FakeApi()

        repeat(times = 4) { i -> api.create(comment = "Заявка ${i + 1}") }
        assertIoFailure { api.create(comment = "Пятая заявка") }

        repeat(times = 6) { assertEquals(8, api.getServices().size) }
        assertIoFailure { api.getServices() }
    }

    @Test
    fun `верный вход возвращает пользователя без кода ошибки`() = runTest {
        val auth = FakeApi().login(username = "RUT", password = "RUT")

        assertTrue(auth.success)
        assertEquals(1L, auth.userId)
        assertNull(auth.errorCode)
    }

    @Test
    fun `неверный пароль и неизвестный пользователь дают код INVALID_CREDENTIALS`() = runTest {
        val api = FakeApi()

        val wrongPassword = api.login(username = "RUT", password = "wrong")
        val unknownUser = api.login(username = "nobody", password = "RUT")

        assertFalse(wrongPassword.success)
        assertEquals(AuthDto.INVALID_CREDENTIALS, wrongPassword.errorCode)
        assertEquals(AuthDto.INVALID_CREDENTIALS, unknownUser.errorCode)
    }

    @Test
    fun `одиннадцатый вход возвращает код UNAVAILABLE независимо от других вызовов`() = runTest {
        val api = FakeApi()

        repeat(times = 6) { api.getServices() }
        repeat(times = 10) {
            assertTrue(api.login(username = "RUT", password = "RUT").success)
        }

        val eleventh = api.login(username = "RUT", password = "RUT")
        assertFalse(eleventh.success)
        assertEquals(AuthDto.UNAVAILABLE, eleventh.errorCode)
    }

    @Test
    fun `второй пользователь входит и видит только свою демо-заявку`() = runTest {
        val api = FakeApi()

        val auth = api.login(username = "user2", password = "user2")
        val requests = api.getRequests(userId = auth.userId)

        assertTrue(auth.success)
        assertEquals(2L, auth.userId)
        assertEquals(1, requests.size)
        assertTrue(requests.all { request -> request.userId == 2L })
    }

    @Test
    fun `заявка первого пользователя не видна второму`() = runTest {
        val api = FakeApi()

        api.createRequest(body = body(userId = 1L))

        assertEquals(1, api.getRequests(userId = 2L).size)
    }

    @Test
    fun `тринадцатый запрос заявок падает независимо от других вызовов`() = runTest {
        val api = FakeApi()

        repeat(times = 4) { i -> api.create(comment = "Заявка ${i + 1}") }
        repeat(times = 12) { api.getRequests(userId = 1L) }

        assertIoFailure { api.getRequests(userId = 1L) }
    }
}
