package ru.course.cityservices.feature.catalog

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
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.model.CatalogState

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogViewModelTest {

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
    fun `catalog Loading gives Loading`() {
        val state = catalogUiState(displayName = "Алиса", catalog = CatalogState.Loading, unreadCount = 3, refreshError = null)

        assertEquals(CatalogUiState.Loading, state)
    }

    @Test
    fun `loaded catalog gives Content with name, services and unread count`() {
        val state = catalogUiState(
            displayName = "Алиса",
            catalog = CatalogState.Loaded(services = listOf(lamp, pothole)),
            unreadCount = 2,
            refreshError = null,
        )

        assertEquals(
            CatalogUiState.Content(displayName = "Алиса", services = listOf(lamp, pothole), unreadCount = 2, error = null),
            state,
        )
    }

    @Test
    fun `failed catalog gives Failed with the catalog error`() {
        val state = catalogUiState(
            displayName = "Алиса",
            catalog = CatalogState.Failed(error = DataError.Offline),
            unreadCount = 0,
            refreshError = DataError.Offline,
        )

        assertEquals(CatalogUiState.Failed(error = DataError.Offline), state)
    }

    @Test
    fun `refresh error keeps loaded services in Content`() {
        val state = catalogUiState(
            displayName = "Алиса",
            catalog = CatalogState.Loaded(services = listOf(lamp)),
            unreadCount = 0,
            refreshError = DataError.Timeout,
        )

        assertEquals(
            CatalogUiState.Content(displayName = "Алиса", services = listOf(lamp), unreadCount = 0, error = DataError.Timeout),
            state,
        )
    }

    @Test
    fun `loaded empty catalog gives Empty, not Content without services`() {
        val state = catalogUiState(
            displayName = "Алиса",
            catalog = CatalogState.Loaded(services = emptyList()),
            unreadCount = 1,
            refreshError = DataError.Offline,
        )

        assertEquals(CatalogUiState.Empty(displayName = "Алиса", unreadCount = 1, error = DataError.Offline), state)
    }

    // ViewModel

    @Test
    fun `view model refreshes catalog on start and shows Content`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog().apply { nextState = CatalogState.Loaded(services = listOf(lamp)) }
        val viewModel = catalogViewModel(catalog = catalog, notifications = FakeNotifications(unread = 1))

        assertEquals(CatalogUiState.Loading, viewModel.state.value)
        runCurrent()

        assertEquals(1, catalog.refreshCalls)
        assertEquals(
            CatalogUiState.Content(displayName = "Алиса", services = listOf(lamp), unreadCount = 1, error = null),
            viewModel.state.value,
        )
    }

    @Test
    fun `unread counter follows notification repository`() = runTest(context = dispatcher) {
        val notifications = FakeNotifications(unread = 0)
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp)))
        val viewModel = catalogViewModel(catalog = catalog, notifications = notifications)
        runCurrent()

        notifications.unreadCount.value = 4
        runCurrent()

        assertEquals(4, (viewModel.state.value as CatalogUiState.Content).unreadCount)
    }

    @Test
    fun `failed first load gives Failed and retry loads catalog`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog().apply {
            nextState = CatalogState.Failed(error = DataError.Offline)
            refreshResult = Outcome.Failure(error = DataError.Offline)
        }
        val viewModel = catalogViewModel(catalog = catalog)
        runCurrent()

        assertEquals(CatalogUiState.Failed(error = DataError.Offline), viewModel.state.value)

        catalog.nextState = CatalogState.Loaded(services = listOf(lamp))
        catalog.refreshResult = Outcome.Success(value = Unit)
        viewModel.onRetry()
        runCurrent()

        assertEquals(
            CatalogUiState.Content(displayName = "Алиса", services = listOf(lamp), unreadCount = 0, error = null),
            viewModel.state.value,
        )
    }

    @Test
    fun `refresh error with loaded catalog is the catalog screen own error`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp))).apply {
            refreshResult = Outcome.Failure(error = DataError.Timeout)
        }
        val viewModel = catalogViewModel(catalog = catalog)
        runCurrent()

        assertEquals(DataError.Timeout, (viewModel.state.value as CatalogUiState.Content).error)
    }

    @Test
    fun `opening a service sends ServiceOpened from view model`() = runTest(context = dispatcher) {
        val analytics = FakeAnalytics()
        val viewModel = catalogViewModel(analytics = analytics)

        viewModel.onServiceOpen(id = pothole.id)

        assertEquals(listOf(AnalyticsEvent.ServiceOpened(id = pothole.id)), analytics.events)
    }

    @Test
    fun `logout goes through SessionRepository`() = runTest(context = dispatcher) {
        val sessions = FakeSessions()
        val viewModel = catalogViewModel(sessions = sessions)

        viewModel.onLogout()
        runCurrent()

        assertEquals(1, sessions.logoutCalls)
    }

    private fun catalogViewModel(
        catalog: FakeCatalog = FakeCatalog(),
        notifications: FakeNotifications = FakeNotifications(),
        sessions: FakeSessions = FakeSessions(),
        analytics: FakeAnalytics = FakeAnalytics(),
    ) = CatalogViewModel(displayName = alice.displayName, catalog = catalog, notifications = notifications, sessions = sessions, analytics = analytics)
}
