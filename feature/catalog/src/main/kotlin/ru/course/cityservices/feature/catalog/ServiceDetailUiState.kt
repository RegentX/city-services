package ru.course.cityservices.feature.catalog

import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.domain.model.CityService
import ru.course.cityservices.domain.model.RequestId

/** Состояние карточки услуги с формой заявки (раздел 8.4). */
sealed interface ServiceDetailUiState {

    /** Каталог ещё загружается. */
    data object Loading : ServiceDetailUiState

    data class Form(
        val service: CityService,
        val comment: String = "",
        val address: String = "",
        val errors: List<ValidationError> = emptyList(),
        val isSubmitting: Boolean = false,
    ) : ServiceDetailUiState

    /** Заявка в очереди отправки. Экран переходит к истории и сообщает, что результат обработан. */
    data class Queued(val requestId: RequestId) : ServiceDetailUiState

    /** Каталог загружен, но услуги в нём нет. Экран предлагает повторить загрузку. */
    data object NotFound : ServiceDetailUiState

    /** Каталог не загрузился ни разу: показывается ошибка и «Повторить». */
    data class LoadFailed(val error: DataError) : ServiceDetailUiState
}

/** Ошибки комментария: показываются под полем комментария. */
val ServiceDetailUiState.Form.commentErrors: List<ValidationError>
    get() = errors.filter { error -> error in COMMENT_ERRORS }

/** Ошибки адреса: показываются под полем адреса. */
val ServiceDetailUiState.Form.addressErrors: List<ValidationError>
    get() = errors.filter { error -> error == ValidationError.ADDRESS_EMPTY }

private val COMMENT_ERRORS = setOf(ValidationError.COMMENT_EMPTY, ValidationError.COMMENT_TOO_SHORT)

/** События карточки услуги. */
sealed interface ServiceDetailEvent {

    /** Каталог дал ответ: услуга найдена (service) или нет (null). */
    data class ServiceResolved(val service: CityService?) : ServiceDetailEvent

    /** Каталог не загрузился. */
    data class CatalogFailed(val error: DataError) : ServiceDetailEvent

    /** Пользователь нажал «Повторить» после ошибки или NotFound. */
    data object RetryStarted : ServiceDetailEvent

    data class CommentChanged(val text: String) : ServiceDetailEvent

    data class AddressChanged(val text: String) : ServiceDetailEvent

    data object SubmitStarted : ServiceDetailEvent

    data class SubmitFinished(val outcome: Outcome<RequestId, List<ValidationError>>) : ServiceDetailEvent
}

/** Чистая функция состояния карточки услуги: новое состояние по текущему и событию. */
internal fun reduceServiceDetail(state: ServiceDetailUiState, event: ServiceDetailEvent): ServiceDetailUiState =
    when (event) {
        // Из Queued услуга снова становится пустой формой: результат обработан
        is ServiceDetailEvent.ServiceResolved -> when (state) {
            ServiceDetailUiState.Loading, is ServiceDetailUiState.Queued ->
                event.service?.let { service -> ServiceDetailUiState.Form(service = service) }
                    ?: ServiceDetailUiState.NotFound

            else -> state
        }

        is ServiceDetailEvent.CatalogFailed ->
            if (state == ServiceDetailUiState.Loading) ServiceDetailUiState.LoadFailed(error = event.error) else state

        ServiceDetailEvent.RetryStarted -> when (state) {
            ServiceDetailUiState.NotFound, is ServiceDetailUiState.LoadFailed -> ServiceDetailUiState.Loading

            else -> state
        }

        is ServiceDetailEvent.CommentChanged -> state.editForm { form ->
            form.copy(comment = event.text, errors = form.errors - COMMENT_ERRORS)
        }

        is ServiceDetailEvent.AddressChanged -> state.editForm { form ->
            form.copy(address = event.text, errors = form.errors - ValidationError.ADDRESS_EMPTY)
        }

        ServiceDetailEvent.SubmitStarted -> state.editForm { form ->
            form.copy(errors = emptyList(), isSubmitting = true)
        }

        is ServiceDetailEvent.SubmitFinished -> when {
            state !is ServiceDetailUiState.Form || !state.isSubmitting -> state

            else -> when (val outcome = event.outcome) {
                is Outcome.Success -> ServiceDetailUiState.Queued(requestId = outcome.value)
                is Outcome.Failure -> state.copy(errors = outcome.error, isSubmitting = false)
            }
        }
    }

// Форма меняется только в режиме редактирования: во время отправки поля заблокированы
private inline fun ServiceDetailUiState.editForm(
    change: (ServiceDetailUiState.Form) -> ServiceDetailUiState.Form,
): ServiceDetailUiState =
    if (this is ServiceDetailUiState.Form && !isSubmitting) change(this) else this
