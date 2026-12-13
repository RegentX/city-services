package ru.course.cityservices.feature.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.CatalogRepository
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.usecase.SubmitRequestUseCase

/**
 * ViewModel карточки услуги. serviceId берётся из маршрута ServiceDetail записи стека
 * и передаётся фабрикой из UserGraph. Карточка может открыться без экрана каталога
 * (восстановление стека после остановки процесса), поэтому она сама загружает каталог
 */
class ServiceDetailViewModel(
    private val serviceId: ServiceId,
    private val catalog: CatalogRepository,
    private val submitRequest: SubmitRequestUseCase,
) : ViewModel() {

    private val mutableState = MutableStateFlow<ServiceDetailUiState>(value = ServiceDetailUiState.Loading)

    val state: StateFlow<ServiceDetailUiState> = mutableState.asStateFlow()

    init {
        load(forceRefresh = false)
    }

    fun onCommentChange(text: String) = dispatch(event = ServiceDetailEvent.CommentChanged(text = text))

    fun onAddressChange(text: String) = dispatch(event = ServiceDetailEvent.AddressChanged(text = text))

    fun onSubmit() {
        val form = mutableState.value as? ServiceDetailUiState.Form ?: return

        // Повторное нажатие во время отправки игнорируется
        if (form.isSubmitting) return

        dispatch(event = ServiceDetailEvent.SubmitStarted)

        viewModelScope.launch {
            val draft = RequestDraft(serviceId = form.service.id, comment = form.comment, address = form.address)
            val outcome = submitRequest(draft = draft)

            dispatch(event = ServiceDetailEvent.SubmitFinished(outcome = outcome))
        }
    }

    /** «Повторить» после ошибки загрузки или NotFound: каталог загружается заново. */
    fun onRetry() {
        val state = mutableState.value
        if (state != ServiceDetailUiState.NotFound && state !is ServiceDetailUiState.LoadFailed) return

        dispatch(event = ServiceDetailEvent.RetryStarted)
        load(forceRefresh = true)
    }

    /** Экран перешёл к истории заявок: при следующем открытии форма снова пустая. */
    fun onQueuedHandled() {
        if (mutableState.value is ServiceDetailUiState.Queued) resolveService()
    }

    private fun load(forceRefresh: Boolean) {
        viewModelScope.launch {
            if (forceRefresh || catalog.state.value !is CatalogState.Loaded) {
                catalog.refresh()
            }

            // Форма строится один раз: последующее обновление каталога не стирает введённый текст
            when (val loaded = catalog.state.first { catalogState -> catalogState !is CatalogState.Loading }) {
                is CatalogState.Failed -> dispatch(event = ServiceDetailEvent.CatalogFailed(error = loaded.error))

                else -> resolveService()
            }
        }
    }

    private fun resolveService() {
        dispatch(event = ServiceDetailEvent.ServiceResolved(service = catalog.getById(id = serviceId)))
    }

    private fun dispatch(event: ServiceDetailEvent) {
        mutableState.update { state -> reduceServiceDetail(state = state, event = event) }
    }
}
