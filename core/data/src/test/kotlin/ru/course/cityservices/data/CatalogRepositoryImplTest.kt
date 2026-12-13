package ru.course.cityservices.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.network.dto.ServiceDto
import java.io.IOException
import java.net.SocketTimeoutException

class CatalogRepositoryImplTest {

    private val api = FakeCityApi()
    private val repository = CatalogRepositoryImpl(api = api)

    private val lighting = CityService(id = ServiceId(value = 2L), title = "Освещение", description = "Фонари", category = "Дворы")

    @Test
    fun `до загрузки каталог в состоянии Loading`() {
        assertEquals(CatalogState.Loading, repository.state.value)
        assertNull(repository.getById(id = ServiceId(value = 2L)))
    }

    @Test
    fun `загрузка каталога`() = runTest {
        api.servicesResult = { listOf(ServiceDto(id = 2L, title = "Освещение", description = "Фонари", category = "Дворы")) }

        val outcome = repository.refresh()

        assertEquals(Outcome.Success(value = Unit), outcome)
        assertEquals(CatalogState.Loaded(services = listOf(lighting)), repository.state.value)
        assertEquals(lighting, repository.getById(id = ServiceId(value = 2L)))
        assertNull(repository.getById(id = ServiceId(value = 99L)))
    }

    @Test
    fun `ошибка сети без каталога даёт Failed`() = runTest {
        api.servicesResult = { throw IOException("Сеть недоступна") }

        val outcome = repository.refresh()

        assertEquals(Outcome.Failure(error = DataError.Offline), outcome)
        assertEquals(CatalogState.Failed(error = DataError.Offline), repository.state.value)
    }

    @Test
    fun `тайм-аут переводится в Timeout`() = runTest {
        api.servicesResult = { throw SocketTimeoutException("тайм-аут") }

        assertEquals(Outcome.Failure(error = DataError.Timeout), repository.refresh())
    }

    @Test
    fun `ошибка обновления не стирает загруженный каталог`() = runTest {
        api.servicesResult = { listOf(ServiceDto(id = 2L, title = "Освещение", description = "Фонари", category = "Дворы")) }
        repository.refresh()
        api.servicesResult = { throw IOException("Сеть недоступна") }

        val outcome = repository.refresh()

        assertEquals(Outcome.Failure(error = DataError.Offline), outcome)
        assertEquals(CatalogState.Loaded(services = listOf(lighting)), repository.state.value)
    }
}
