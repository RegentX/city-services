package ru.course.cityservices.domain.usecase

import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestValidator
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId

/** Новая заявка: проверка, постановка в очередь, событие RequestQueued. */
class SubmitRequestUseCase(
    private val requests: RequestRepository,
    private val analytics: Analytics,
) {

    suspend operator fun invoke(draft: RequestDraft): Outcome<RequestId, List<ValidationError>> {
        val errors = RequestValidator.validate(comment = draft.comment, address = draft.address)
        if (errors.isNotEmpty()) {
            return Outcome.Failure(error = errors)
        }

        val id = requests.enqueue(draft = draft)
        analytics.track(event = AnalyticsEvent.RequestQueued(id = id))

        return Outcome.Success(value = id)
    }
}
