package ru.course.cityservices.domain.model

import ru.course.cityservices.domain.DataError

/** Состояние каталога услуг в памяти. */
sealed interface CatalogState {

    data object Loading : CatalogState

    data class Loaded(val services: List<CityService>) : CatalogState

    data class Failed(val error: DataError) : CatalogState
}
