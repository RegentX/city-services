package ru.course.cityservices.di

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.isActive
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import ru.course.cityservices.feature.catalog.CatalogViewModel

@OptIn(ExperimentalCoroutinesApi::class)
class SessionManagerTest {

    private class ScreenViewModel : ViewModel() {

        var cleared = false

        override fun onCleared() {
            cleared = true
        }
    }

    private class Env(scope: TestScope) {
        val sessions = FakeSessions()
        val graphs = GraphFactory(dispatcher = UnconfinedTestDispatcher(scheduler = scope.testScheduler), sessions = sessions)
        val manager = SessionManager(
            scope = scope.backgroundScope,
            sessions = sessions,
            createGraph = graphs::create,
        )
    }

    private val envs = mutableListOf<Env>()

    @Before
    fun setUp() {
        // viewModelScope экранов работает на Dispatchers.Main
        Dispatchers.setMain(dispatcher = UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        envs.forEach { env -> env.graphs.closeAll() }
        Dispatchers.resetMain()
    }

    private fun TestScope.env(): Env = Env(scope = this).also { env ->
        envs += env
        env.manager.start()
        runCurrent()
    }

    private fun Env.loggedIn(): SessionState.LoggedIn = manager.state.value as SessionState.LoggedIn

    private fun screenViewModel(graph: UserGraph): ScreenViewModel =
        ViewModelProvider(owner = graph, factory = viewModelFactory { initializer { ScreenViewModel() } })[ScreenViewModel::class.java]

    @Test
    fun `до чтения DataStore состояние Restoring`() = runTest {
        val env = env()

        assertEquals(SessionState.Restoring, env.manager.state.value)
    }

    @Test
    fun `нет сохранённого сеанса - LoggedOut`() = runTest {
        val env = env()

        env.sessions.session.emit(value = null)
        runCurrent()

        assertEquals(SessionState.LoggedOut, env.manager.state.value)
        assertTrue(env.graphs.created.isEmpty())
    }

    @Test
    fun `восстановление сеанса - LoggedIn с графом этого пользователя`() = runTest {
        val env = env()

        env.sessions.session.emit(value = alice)
        runCurrent()

        assertEquals(alice, env.loggedIn().graph.session)
        assertEquals(1, env.graphs.created.size)
        // Очередь прошлого сеанса проверяется при создании графа
        assertEquals(1, env.graphs.reconciled)
    }

    @Test
    fun `вход создаёт новый UserGraph`() = runTest {
        val env = env()
        env.sessions.session.emit(value = null)
        runCurrent()

        env.sessions.login(username = "RUT", password = "RUT")
        runCurrent()

        assertSame(env.graphs.created.single(), env.loggedIn().graph)
        assertEquals(alice, env.loggedIn().graph.session)
    }

    @Test
    fun `выход из каталога - LoggedOut только после очистки DataStore, граф закрыт (Ф3)`() = runTest {
        val env = env()
        env.sessions.session.emit(value = alice)
        runCurrent()
        val graph = env.loggedIn().graph
        val catalog = ViewModelProvider(owner = graph, factory = graph.catalogViewModelFactory)[CatalogViewModel::class.java]
        val gate = CompletableDeferred<Unit>()
        env.sessions.logoutGate = gate

        // Путь приложения: кнопка «Выйти» → CatalogViewModel → SessionRepository.logout()
        catalog.onLogout()
        runCurrent()

        // DataStore ещё не очищен: сеанс и граф живы
        assertSame(graph, env.loggedIn().graph)
        assertTrue(graph.scope.isActive)

        gate.complete(value = Unit)
        runCurrent()

        assertEquals(SessionState.LoggedOut, env.manager.state.value)
        assertFalse(graph.scope.isActive)
        assertTrue(graph.viewModelStore.keys().isEmpty())
    }

    @Test
    fun `смена пользователя закрывает старый граф и его ViewModel (Ф17)`() = runTest {
        val env = env()
        env.sessions.session.emit(value = alice)
        runCurrent()
        val old = env.loggedIn().graph
        val oldScreen = screenViewModel(graph = old)

        env.sessions.session.emit(value = bob)
        runCurrent()

        val current = env.loggedIn().graph
        assertEquals(bob, current.session)
        assertFalse(old.scope.isActive)
        assertTrue(oldScreen.cleared)
        assertTrue(old.viewModelStore.keys().isEmpty())
        assertTrue(current.scope.isActive)
        assertEquals(2, env.graphs.created.size)
    }

    @Test
    fun `повтор того же сеанса не пересоздаёт граф`() = runTest {
        val env = env()
        env.sessions.session.emit(value = alice)
        runCurrent()
        val graph = env.loggedIn().graph

        env.sessions.session.emit(value = alice)
        runCurrent()

        assertSame(graph, env.loggedIn().graph)
        assertTrue(graph.scope.isActive)
        assertEquals(1, env.graphs.created.size)
    }
}
