package ru.course.cityservices.feature.notifications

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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.NotificationId

@OptIn(ExperimentalCoroutinesApi::class)
class NotificationsViewModelTest {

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
        assertEquals(NotificationsUiState.Loading, notificationsUiState(notifications = null))
    }

    @Test
    fun `empty list gives Empty`() {
        assertEquals(NotificationsUiState.Empty, notificationsUiState(notifications = emptyList()))
    }

    @Test
    fun `list gives Content with statuses, keys and read marks in repository order`() {
        val state = notificationsUiState(
            notifications = listOf(
                notification(id = 2, from = RequestStatus.ACCEPTED, to = RequestStatus.IN_PROGRESS),
                notification(id = 1, isRead = true),
            ),
        )

        val items = (state as NotificationsUiState.Content).items
        assertEquals(listOf(NotificationId(value = 2), NotificationId(value = 1)), items.map { item -> item.id })
        assertEquals(RequestStatus.ACCEPTED, items[0].from)
        assertEquals(RequestStatus.IN_PROGRESS, items[0].to)
        assertFalse(items[0].isRead)
        assertTrue(items[1].isRead)
    }

    @Test
    fun `notification text is built from from and to statuses`() {
        val item = (notificationsUiState(
            notifications = listOf(notification(id = 1, from = RequestStatus.IN_PROGRESS, to = RequestStatus.DONE)),
        ) as NotificationsUiState.Content).items.single()

        assertEquals("Статус заявки: В работе → Выполнена", item.text())
    }

    // ViewModel

    @Test
    fun `ViewModel shows Empty for empty repository`() = runTest(context = dispatcher) {
        val viewModel = NotificationsViewModel(notifications = FakeNotifications())
        runCurrent()

        assertEquals(NotificationsUiState.Empty, viewModel.state.value)
    }

    @Test
    fun `ViewModel shows Content from repository and follows the flow`() = runTest(context = dispatcher) {
        val repository = FakeNotifications(initial = listOf(notification(id = 1)))
        val viewModel = NotificationsViewModel(notifications = repository)
        runCurrent()

        repository.notifications.value = listOf(notification(id = 2), notification(id = 1))
        runCurrent()

        val state = viewModel.state.value as NotificationsUiState.Content
        assertEquals(listOf(2L, 1L), state.items.map { item -> item.id.value })
    }

    @Test
    fun `click passes the notification id to repository markRead`() = runTest(context = dispatcher) {
        val repository = FakeNotifications(initial = listOf(notification(id = 1), notification(id = 2)))
        val viewModel = NotificationsViewModel(notifications = repository)
        runCurrent()

        viewModel.onNotificationClick(id = NotificationId(value = 2))
        runCurrent()

        // ViewModel не меняет состояние сама: отметка о прочтении придёт из потока хранилища (П7)
        assertEquals(listOf(NotificationId(value = 2)), repository.markReadCalls)
    }

    @Test
    fun `read mark from the repository flow reaches the state`() = runTest(context = dispatcher) {
        val repository = FakeNotifications(initial = listOf(notification(id = 1)))
        val viewModel = NotificationsViewModel(notifications = repository)
        runCurrent()

        repository.notifications.value = listOf(notification(id = 1, isRead = true))
        runCurrent()

        assertTrue((viewModel.state.value as NotificationsUiState.Content).items.single().isRead)
    }
}
