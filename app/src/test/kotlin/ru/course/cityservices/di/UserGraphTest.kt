package ru.course.cityservices.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.ErrorSource
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId

@OptIn(ExperimentalCoroutinesApi::class)
class UserGraphTest {

    private class ScreenViewModel : ViewModel() {

        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    @Test
    fun `close() вызывает onCleared у ViewModel из viewModelStore`() = runTest {
        val graph = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = testScheduler)).create(session = alice)
        val factory = viewModelFactory { initializer { ScreenViewModel() } }
        val viewModel = ViewModelProvider(owner = graph, factory = factory)[ScreenViewModel::class.java]

        graph.close()

        assertTrue(viewModel.cleared)
    }

    @Test
    fun `close() отменяет корутины сеанса и опрос`() = runTest {
        val graph = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = testScheduler)).create(session = alice)
        val job = graph.scope.launch { awaitCancellation() }
        // Задача, которую опрос запустил в scope сеанса при создании графа
        val polling = (graph.sync as FakeSync).job

        graph.close()

        assertTrue(job.isCancelled)
        assertTrue(polling.isCancelled)
    }

    @Test
    fun `ошибка задачи сеанса уходит в аналитику и не останавливает другие задачи`() = runTest {
        val factory = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = testScheduler))
        val graph = factory.create(session = alice)
        val polling = (graph.sync as FakeSync).job

        graph.scope.launch { error("Room недоступна") }

        assertEquals(
            listOf(AnalyticsEvent.UnexpectedError(source = ErrorSource.SESSION, reason = "java.lang.IllegalStateException: Room недоступна")),
            factory.analytics.events,
        )
        assertTrue(polling.isActive)
        graph.close()
    }

    @Test
    fun `граф ставит в очередь заявки прошлого сеанса при создании`() = runTest {
        val factory = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = testScheduler))

        factory.create(session = alice).close()

        assertEquals(1, factory.reconciled)
    }

    @Test
    fun `submitRequest ставит заявку в хранилище этого сеанса`() = runTest {
        val factory = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = testScheduler))
        val graph = factory.create(session = alice)
        val draft = RequestDraft(serviceId = ServiceId(value = 1), comment = "Не горит фонарь у дома", address = "Ленина, 1")

        val outcome = graph.submitRequest(draft)

        assertEquals(Outcome.Success(value = RequestId(value = "user1-req-1")), outcome)
        assertEquals(listOf(draft), factory.requests.getValue(alice.userId).enqueued)
        graph.close()
    }
}
