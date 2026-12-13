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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.domain.model.CatalogState
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.usecase.SubmitRequestUseCase

@OptIn(ExperimentalCoroutinesApi::class)
class ServiceDetailViewModelTest {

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
    fun `editing a field removes only the errors of that field`() {
        val form = ServiceDetailUiState.Form(
            service = lamp,
            errors = listOf(ValidationError.COMMENT_TOO_SHORT, ValidationError.ADDRESS_EMPTY),
        )

        val state = reduceServiceDetail(state = form, event = ServiceDetailEvent.CommentChanged(text = "Фонарь"))

        assertEquals(form.copy(comment = "Фонарь", errors = listOf(ValidationError.ADDRESS_EMPTY)), state)
    }

    @Test
    fun `form does not change while submitting`() {
        val form = ServiceDetailUiState.Form(service = lamp, comment = "Не горит фонарь", isSubmitting = true)

        val state = reduceServiceDetail(state = form, event = ServiceDetailEvent.AddressChanged(text = "Ленина, 1"))

        assertEquals(form, state)
    }

    // ViewModel

    @Test
    fun `form appears when catalog has the service`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog()
        val viewModel = detailViewModel(catalog = catalog)
        runCurrent()

        assertEquals(ServiceDetailUiState.Loading, viewModel.state.value)

        catalog.state.value = CatalogState.Loaded(services = listOf(lamp, pothole))
        runCurrent()

        assertEquals(ServiceDetailUiState.Form(service = lamp), viewModel.state.value)
    }

    @Test
    fun `card opened without the catalog screen loads the catalog itself`() = runTest(context = dispatcher) {
        // Восстановление стека после остановки процесса: каталог в памяти ещё не загружен
        val catalog = FakeCatalog().apply { nextState = CatalogState.Loaded(services = listOf(lamp)) }
        val viewModel = detailViewModel(catalog = catalog)
        runCurrent()

        assertEquals(1, catalog.refreshCalls)
        assertEquals(ServiceDetailUiState.Form(service = lamp), viewModel.state.value)
    }

    @Test
    fun `loaded catalog is not loaded again`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp)))
        detailViewModel(catalog = catalog)
        runCurrent()

        assertEquals(0, catalog.refreshCalls)
    }

    @Test
    fun `failed catalog gives LoadFailed and retry shows the form`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog().apply {
            nextState = CatalogState.Failed(error = DataError.Offline)
            refreshResult = Outcome.Failure(error = DataError.Offline)
        }
        val viewModel = detailViewModel(catalog = catalog)
        runCurrent()

        assertEquals(ServiceDetailUiState.LoadFailed(error = DataError.Offline), viewModel.state.value)

        catalog.nextState = CatalogState.Loaded(services = listOf(lamp))
        catalog.refreshResult = Outcome.Success(value = Unit)
        viewModel.onRetry()
        runCurrent()

        assertEquals(2, catalog.refreshCalls)
        assertEquals(ServiceDetailUiState.Form(service = lamp), viewModel.state.value)
    }

    @Test
    fun `retry after NotFound loads the catalog again`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp)))
        val viewModel = detailViewModel(catalog = catalog, serviceId = pothole.id)
        runCurrent()
        assertEquals(ServiceDetailUiState.NotFound, viewModel.state.value)

        catalog.nextState = CatalogState.Loaded(services = listOf(lamp, pothole))
        viewModel.onRetry()
        runCurrent()

        assertEquals(ServiceDetailUiState.Form(service = pothole), viewModel.state.value)
    }

    @Test
    fun `later catalog refresh does not clear typed text`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp)))
        val viewModel = detailViewModel(catalog = catalog)
        runCurrent()
        viewModel.onCommentChange(text = "Не горит фонарь у подъезда")

        catalog.state.value = CatalogState.Loaded(services = listOf(lamp, pothole))
        runCurrent()

        assertEquals("Не горит фонарь у подъезда", (viewModel.state.value as ServiceDetailUiState.Form).comment)
    }

    @Test
    fun `second submit while sending is ignored`() = runTest(context = dispatcher) {
        val requests = FakeRequests()
        val viewModel = detailViewModel(requests = requests)
        runCurrent()
        viewModel.onCommentChange(text = "Не горит фонарь у подъезда")
        viewModel.onAddressChange(text = "Ленина, 1")

        viewModel.onSubmit()
        viewModel.onSubmit()
        runCurrent()

        assertEquals(1, requests.enqueued.size)
    }

    @Test
    fun `unknown service gives NotFound`() = runTest(context = dispatcher) {
        val catalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp)))
        val viewModel = detailViewModel(catalog = catalog, serviceId = ServiceId(value = 99))
        runCurrent()

        assertEquals(ServiceDetailUiState.NotFound, viewModel.state.value)
    }

    @Test
    fun `invalid form shows errors at fields and does not enqueue`() = runTest(context = dispatcher) {
        val requests = FakeRequests()
        val viewModel = detailViewModel(requests = requests)
        runCurrent()

        viewModel.onCommentChange(text = "Фонарь")
        viewModel.onSubmit()
        runCurrent()

        val form = viewModel.state.value as ServiceDetailUiState.Form
        assertEquals(listOf(ValidationError.COMMENT_TOO_SHORT), form.commentErrors)
        assertEquals(listOf(ValidationError.ADDRESS_EMPTY), form.addressErrors)
        assertEquals(false, form.isSubmitting)
        assertTrue(requests.enqueued.isEmpty())
    }

    @Test
    fun `valid form gives Queued and enqueues the draft`() = runTest(context = dispatcher) {
        val requests = FakeRequests()
        val analytics = FakeAnalytics()
        val viewModel = detailViewModel(requests = requests, analytics = analytics)
        runCurrent()

        viewModel.onCommentChange(text = "Не горит фонарь у подъезда")
        viewModel.onAddressChange(text = "Ленина, 1")
        viewModel.onSubmit()

        assertTrue((viewModel.state.value as ServiceDetailUiState.Form).isSubmitting)
        runCurrent()

        assertEquals(ServiceDetailUiState.Queued(requestId = RequestId(value = "req-1")), viewModel.state.value)
        assertEquals(
            listOf(RequestDraft(serviceId = lamp.id, comment = "Не горит фонарь у подъезда", address = "Ленина, 1")),
            requests.enqueued,
        )
        assertEquals(listOf(AnalyticsEvent.RequestQueued(id = RequestId(value = "req-1"))), analytics.events)
    }

    @Test
    fun `handled Queued returns an empty form`() = runTest(context = dispatcher) {
        val viewModel = detailViewModel()
        runCurrent()
        viewModel.onCommentChange(text = "Не горит фонарь у подъезда")
        viewModel.onAddressChange(text = "Ленина, 1")
        viewModel.onSubmit()
        runCurrent()

        viewModel.onQueuedHandled()

        assertEquals(ServiceDetailUiState.Form(service = lamp), viewModel.state.value)
    }

    @Test
    fun `submit result for a finished form is ignored`() {
        val queued = ServiceDetailUiState.Queued(requestId = RequestId(value = "req-1"))

        val state = reduceServiceDetail(
            state = queued,
            event = ServiceDetailEvent.SubmitFinished(outcome = Outcome.Success(value = RequestId(value = "req-2"))),
        )

        assertEquals(queued, state)
    }

    private fun detailViewModel(
        catalog: FakeCatalog = FakeCatalog(initial = CatalogState.Loaded(services = listOf(lamp, pothole))),
        serviceId: ServiceId = lamp.id,
        requests: FakeRequests = FakeRequests(),
        analytics: FakeAnalytics = FakeAnalytics(),
    ) = ServiceDetailViewModel(
        serviceId = serviceId,
        catalog = catalog,
        submitRequest = SubmitRequestUseCase(requests = requests, analytics = analytics),
    )
}
