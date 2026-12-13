package ru.course.cityservices.domain

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.domain.RequestStatus.ACCEPTED
import ru.course.cityservices.domain.RequestStatus.CREATED
import ru.course.cityservices.domain.RequestStatus.DONE
import ru.course.cityservices.domain.RequestStatus.IN_PROGRESS

class StatusRulesTest {

    @Test
    fun `переходы на один шаг вперёд`() {
        assertEquals(StatusTransition.FORWARD, StatusRules.classify(CREATED, ACCEPTED))
        assertEquals(StatusTransition.FORWARD, StatusRules.classify(ACCEPTED, IN_PROGRESS))
        assertEquals(StatusTransition.FORWARD, StatusRules.classify(IN_PROGRESS, DONE))
    }

    @Test
    fun `переходы вперёд через шаг`() {
        assertEquals(StatusTransition.FORWARD_SKIPPED, StatusRules.classify(CREATED, IN_PROGRESS))
        assertEquals(StatusTransition.FORWARD_SKIPPED, StatusRules.classify(CREATED, DONE))
        assertEquals(StatusTransition.FORWARD_SKIPPED, StatusRules.classify(ACCEPTED, DONE))
    }

    @Test
    fun `переходы назад`() {
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(ACCEPTED, CREATED))
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(IN_PROGRESS, CREATED))
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(IN_PROGRESS, ACCEPTED))
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(DONE, CREATED))
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(DONE, ACCEPTED))
        assertEquals(StatusTransition.BACKWARD, StatusRules.classify(DONE, IN_PROGRESS))
    }

    @Test
    fun `тот же статус – без перехода`() {
        RequestStatus.entries.forEach { status ->
            assertEquals(StatusTransition.UNCHANGED, StatusRules.classify(status, status))
        }
    }

    @Test
    fun `все 16 пар статусов классифицированы`() {
        val counts = RequestStatus.entries
            .flatMap { from -> RequestStatus.entries.map { to -> StatusRules.classify(from, to) } }
            .groupingBy { it }
            .eachCount()

        assertEquals(
            mapOf(
                StatusTransition.UNCHANGED to 4,
                StatusTransition.FORWARD to 3,
                StatusTransition.FORWARD_SKIPPED to 3,
                StatusTransition.BACKWARD to 6,
            ),
            counts,
        )
    }

    @Test
    fun `выполненная заявка – конечный статус`() {
        assertEquals(true, StatusRules.isTerminal(DONE))
        assertEquals(listOf(CREATED, ACCEPTED, IN_PROGRESS), RequestStatus.entries.filterNot(StatusRules::isTerminal))
    }

    @Test
    fun `имя перечисления разбирается, незнакомая строка - null`() {
        RequestStatus.entries.forEach { status -> assertEquals(status, RequestStatus.fromName(status.name)) }
        assertEquals(null, RequestStatus.fromName("CANCELLED"))
        assertEquals(null, RequestStatus.fromName("Создана"))
    }
}
