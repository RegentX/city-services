package ru.course.cityservices.feature.requests

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestId

@OptIn(ExperimentalCoroutinesApi::class)
class RequestsViewModelTest {

    private lateinit var dispatcher: TestDispatcher

    @Before
    fun setUp() {
        dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher = dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    // Чистая функция состояния

    @Test
    fun `no list yet gives Loading`() {
        val state = requestsUiState(requests = null, filter = StatusFilter.ALL, sync = SyncStatus.Idle)

        assertEquals(RequestsUiState.Loading, state)
    }

    @Test
    fun `empty list with failed sync gives Empty with sync error`() {
        val state = requestsUiState(
            requests = emptyList(),
            filter = StatusFilter.ALL,
            sync = SyncStatus.Failed(error = DataError.Offline),
        )

        assertEquals(RequestsUiState.Empty(filter = StatusFilter.ALL, syncError = DataError.Offline), state)
    }

    @Test
    fun `filter keeps only requests with the selected status`() {
        val requests = listOf(
            request(id = "a", createdAtSeconds = 1, status = RequestStatus.CREATED),
            request(id = "b", createdAtSeconds = 2, status = RequestStatus.DONE),
            request(id = "c", createdAtSeconds = 3, status = RequestStatus.CREATED),
        )

        val state = requestsUiState(requests = requests, filter = StatusFilter.CREATED, sync = SyncStatus.Idle)

        state as RequestsUiState.Content
        assertEquals(listOf("c", "a"), state.items.map { item -> item.id.value })
        assertEquals(StatusFilter.CREATED, state.filter)
        assertNull(state.syncError)
    }

    @Test
    fun `status filter hides requests rejected by the server`() {
        val requests = listOf(
            request(id = "queued", createdAtSeconds = 2, delivery = DeliveryState.PENDING),
            request(id = "rejected", createdAtSeconds = 1, delivery = DeliveryState.REJECTED, rejectReason = "Нет дома"),
        )

        val created = requestsUiState(requests = requests, filter = StatusFilter.CREATED, sync = SyncStatus.Idle)
        val all = requestsUiState(requests = requests, filter = StatusFilter.ALL, sync = SyncStatus.Idle)

        assertEquals(listOf("queued"), (created as RequestsUiState.Content).items.map { item -> item.id.value })
        assertEquals(listOf("queued", "rejected"), (all as RequestsUiState.Content).items.map { item -> item.id.value })
    }

    @Test
    fun `filter titles come from status texts`() {
        assertEquals(listOf("Все", "Создана", "Принята", "В работе", "Выполнена"), allFilters.map { filter -> filter.title })
    }

    @Test
    fun `filter without matches gives Empty`() {
        val requests = listOf(request(id = "a", createdAtSeconds = 1, status = RequestStatus.CREATED))

        val state = requestsUiState(requests = requests, filter = StatusFilter.DONE, sync = SyncStatus.Idle)

        assertEquals(RequestsUiState.Empty(filter = StatusFilter.DONE, syncError = null), state)
    }

    @Test
    fun `requests are sorted by date, newest first`() {
        val requests = listOf(
            request(id = "old", createdAtSeconds = 10),
            request(id = "new", createdAtSeconds = 30),
            request(id = "mid", createdAtSeconds = 20),
        )

        val state = requestsUiState(requests = requests, filter = StatusFilter.ALL, sync = SyncStatus.Idle)

        assertEquals(listOf("new", "mid", "old"), (state as RequestsUiState.Content).items.map { item -> item.id.value })
    }

    @Test
    fun `pending and rejected requests keep delivery state, only rejected keeps reason`() {
        val requests = listOf(
            request(id = "pending", createdAtSeconds = 2, delivery = DeliveryState.PENDING, rejectReason = "лишнее"),
            request(id = "rejected", createdAtSeconds = 1, delivery = DeliveryState.REJECTED, rejectReason = "Адрес вне города"),
        )

        val items = (requestsUiState(requests = requests, filter = StatusFilter.ALL, sync = SyncStatus.Idle)
            as RequestsUiState.Content).items

        assertEquals(DeliveryState.PENDING, items[0].delivery)
        assertNull(items[0].serverId)
        assertNull(items[0].rejectReason)
        assertEquals(DeliveryState.REJECTED, items[1].delivery)
        assertEquals("Адрес вне города", items[1].rejectReason)
    }

    @Test
    fun `running sync marks Content as refreshing`() {
        val requests = listOf(request(id = "a", createdAtSeconds = 1))

        val state = requestsUiState(requests = requests, filter = StatusFilter.ALL, sync = SyncStatus.Running)

        assertTrue((state as RequestsUiState.Content).isRefreshing)
    }

    // ViewModel

    @Test
    fun `ViewModel calls refreshNow on start`() = runTest(context = dispatcher) {
        val sync = FakeSync()

        RequestsViewModel(requests = FakeRequests(), sync = sync)
        runCurrent()

        assertEquals(1, sync.refreshCalls)
    }

    @Test
    fun `ViewModel shows repository list and applies selected filter`() = runTest(context = dispatcher) {
        val repository = FakeRequests(
            initial = listOf(
                request(id = "a", createdAtSeconds = 1, status = RequestStatus.CREATED),
                request(id = "b", createdAtSeconds = 2, status = RequestStatus.DONE),
            ),
        )
        val viewModel = RequestsViewModel(requests = repository, sync = FakeSync())
        runCurrent()

        viewModel.onFilterSelect(value = StatusFilter.DONE)
        runCurrent()

        val state = viewModel.state.value as RequestsUiState.Content
        assertEquals(listOf(RequestId(value = "b")), state.items.map { item -> item.id })
        assertEquals(StatusFilter.DONE, state.filter)
    }

    @Test
    fun `ViewModel shows sync error from RequestSync`() = runTest(context = dispatcher) {
        val sync = FakeSync()
        val viewModel = RequestsViewModel(requests = FakeRequests(), sync = sync)
        runCurrent()

        sync.status.value = SyncStatus.Failed(error = DataError.Timeout)
        runCurrent()

        assertEquals(RequestsUiState.Empty(filter = StatusFilter.ALL, syncError = DataError.Timeout), viewModel.state.value)
    }

    @Test
    fun `onRefresh asks RequestSync again`() = runTest(context = dispatcher) {
        val sync = FakeSync()
        val viewModel = RequestsViewModel(requests = FakeRequests(), sync = sync)
        runCurrent()

        viewModel.onRefresh()
        runCurrent()

        assertEquals(2, sync.refreshCalls)
    }
}
