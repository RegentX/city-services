package ru.course.cityservices.domain.usecase

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.FakeAnalytics
import ru.course.cityservices.domain.FakeRequests
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId

class SubmitRequestUseCaseTest {

    private val requests = FakeRequests()
    private val analytics = FakeAnalytics()
    private val submit = SubmitRequestUseCase(requests = requests, analytics = analytics)

    private fun draft(comment: String = "Яма перед подъездом, примерно 30 см.", address: String = "ул. Ленина, 1") =
        RequestDraft(serviceId = ServiceId(value = 3), comment = comment, address = address)

    @Test
    fun `верная заявка ставится в очередь и отправляет событие`() = runTest {
        val result = submit(draft())

        assertEquals(Outcome.Success(value = RequestId(value = "req-1")), result)
        assertEquals(listOf(draft()), requests.enqueued)
        assertEquals(listOf(AnalyticsEvent.RequestQueued(id = RequestId(value = "req-1"))), analytics.events)
    }

    @Test
    fun `заявка без адреса не ставится в очередь`() = runTest {
        val result = submit(draft(address = " "))

        assertEquals(Outcome.Failure(error = listOf(ValidationError.ADDRESS_EMPTY)), result)
        assertEquals(emptyList<RequestDraft>(), requests.enqueued)
        assertEquals(emptyList<AnalyticsEvent>(), analytics.events)
    }

    @Test
    fun `все ошибки формы возвращаются сразу`() = runTest {
        val result = submit(draft(comment = "яма", address = ""))

        assertEquals(
            Outcome.Failure(error = listOf(ValidationError.COMMENT_TOO_SHORT, ValidationError.ADDRESS_EMPTY)),
            result,
        )
        assertEquals(emptyList<RequestDraft>(), requests.enqueued)
    }
}
