package ru.course.cityservices.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.toDomain
import java.io.IOException

/**
 * Каталог услуг в памяти. Ошибка обновления не стирает уже загруженный каталог:
 * состояние Failed бывает только, если каталога ещё нет
 */
internal class CatalogRepositoryImpl(private val api: CityApi) : CatalogRepository {

    private val mutableState = MutableStateFlow<CatalogState>(value = CatalogState.Loading)

    override val state: StateFlow<CatalogState> = mutableState.asStateFlow()

    override suspend fun refresh(): Outcome<Unit, DataError> = try {
        val services = api.getServices().map { dto -> dto.toDomain() }
        mutableState.value = CatalogState.Loaded(services = services)

        Outcome.Success(value = Unit)
    } catch (exception: IOException) {
        val error = exception.toDataError()
        if (mutableState.value !is CatalogState.Loaded) {
            mutableState.value = CatalogState.Failed(error = error)
        }

        Outcome.Failure(error = error)
    }

    override fun getById(id: ServiceId): CityService? =
        (mutableState.value as? CatalogState.Loaded)?.services?.firstOrNull { service -> service.id == id }
}
