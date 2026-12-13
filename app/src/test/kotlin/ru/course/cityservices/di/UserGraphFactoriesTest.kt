package ru.course.cityservices.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.NotificationId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.feature.catalog.CatalogUiState
import ru.course.cityservices.feature.catalog.CatalogViewModel
import ru.course.cityservices.feature.catalog.ServiceDetailViewModel
import ru.course.cityservices.feature.notifications.NotificationsViewModel
import ru.course.cityservices.feature.requests.RequestsViewModel

// Фабрики UserGraph создают ViewModel с хранилищами и опросом этого сеанса (ADR-005)
@OptIn(ExperimentalCoroutinesApi::class)
class UserGraphFactoriesTest {

    private lateinit var dispatcher: TestDispatcher

    private lateinit var factory: GraphFactory

    private lateinit var graph: UserGraph

    @Before
    fun setUp() {
        dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher = dispatcher)
        factory = GraphFactory(dispatcher = dispatcher)
        graph = factory.create(session = alice)
    }

    @After
    fun tearDown() {
        factory.closeAll()
        Dispatchers.resetMain()
    }

    private inline fun <reified T : ViewModel> create(viewModelFactory: ViewModelProvider.Factory): T =
        ViewModelProvider(owner = graph, factory = viewModelFactory)[T::class.java]

    @Test
    fun `каталог обновляет каталог и выходит через хранилище сеанса`() = runTest(context = dispatcher) {
        val viewModel = create<CatalogViewModel>(viewModelFactory = graph.catalogViewModelFactory)

        viewModel.onLogout()

        assertEquals(1, factory.catalog.refreshes)
        assertNull(factory.sessions.session.replayCache.single())
    }

    @Test
    fun `карточка услуги ищет услугу из маршрута`() = runTest(context = dispatcher) {
        create<ServiceDetailViewModel>(viewModelFactory = graph.serviceDetailViewModelFactory(serviceId = ServiceId(value = 7)))

        factory.catalog.state.value = CatalogState.Loaded(services = emptyList())

        assertEquals(listOf(ServiceId(value = 7)), factory.catalog.requested)
    }

    @Test
    fun `история заявок опрашивает RequestSync этого сеанса при открытии`() = runTest(context = dispatcher) {
        create<RequestsViewModel>(viewModelFactory = graph.requestsViewModelFactory)

        assertEquals(1, (graph.sync as FakeSync).refreshes)
    }

    @Test
    fun `уведомления отмечаются прочитанными в хранилище сеанса`() = runTest(context = dispatcher) {
        val viewModel = create<NotificationsViewModel>(viewModelFactory = graph.notificationsViewModelFactory)

        viewModel.onNotificationClick(id = NotificationId(value = 3))

        assertEquals(listOf(NotificationId(value = 3)), factory.notifications.getValue(alice.userId).marked)
    }

    @Test
    fun `графы разных пользователей получают свои хранилища (Ф17)`() = runTest(context = dispatcher) {
        val bobGraph = factory.create(session = bob)
        val aliceScreen = create<NotificationsViewModel>(viewModelFactory = graph.notificationsViewModelFactory)
        val bobFactory = bobGraph.notificationsViewModelFactory
        val bobScreen = ViewModelProvider(owner = bobGraph, factory = bobFactory)[NotificationsViewModel::class.java]

        aliceScreen.onNotificationClick(id = NotificationId(value = 1))
        bobScreen.onNotificationClick(id = NotificationId(value = 2))

        assertEquals(listOf(NotificationId(value = 1)), factory.notifications.getValue(alice.userId).marked)
        assertEquals(listOf(NotificationId(value = 2)), factory.notifications.getValue(bob.userId).marked)
    }

    @Test
    fun `каталог показывает имя пользователя этого сеанса`() = runTest(context = dispatcher) {
        val viewModel = create<CatalogViewModel>(viewModelFactory = graph.catalogViewModelFactory)

        factory.catalog.state.value = CatalogState.Loaded(services = emptyList())

        assertEquals(alice.displayName, (viewModel.state.value as CatalogUiState.Empty).displayName)
    }
}
