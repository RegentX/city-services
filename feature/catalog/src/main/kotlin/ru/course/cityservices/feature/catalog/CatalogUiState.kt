package ru.course.cityservices.feature.catalog

import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.CityService

/** Состояние экрана каталога (раздел 8.4). */
sealed interface CatalogUiState {

    data object Loading : CatalogUiState

    /** Каталог загружен, но услуг в нём нет. error – ошибка последнего обновления. */
    data class Empty(
        val displayName: String,
        val unreadCount: Int,
        val error: DataError?,
    ) : CatalogUiState

    /** Каталог загружен, services не пуст. error – ошибка последнего обновления, каталог при этом остаётся. */
    data class Content(
        val displayName: String,
        val services: List<CityService>,
        val unreadCount: Int,
        val error: DataError?,
    ) : CatalogUiState

    /** Каталог не загружен ни разу. */
    data class Failed(val error: DataError) : CatalogUiState
}

/**
 * Чистая функция состояния каталога. Ошибка каталога своя: она приходит из refresh()
 * этого экрана, а не из общего состояния приложения
 */
internal fun catalogUiState(
    displayName: String,
    catalog: CatalogState,
    unreadCount: Int,
    refreshError: DataError?,
): CatalogUiState = when (catalog) {
    CatalogState.Loading -> CatalogUiState.Loading
    is CatalogState.Failed -> CatalogUiState.Failed(error = catalog.error)
    is CatalogState.Loaded -> if (catalog.services.isEmpty()) {
        CatalogUiState.Empty(displayName = displayName, unreadCount = unreadCount, error = refreshError)
    } else {
        CatalogUiState.Content(
            displayName = displayName,
            services = catalog.services,
            unreadCount = unreadCount,
            error = refreshError,
        )
    }
}
