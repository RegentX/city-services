package ru.course.cityservices.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.Session

/**
 * Следит за SessionRepository.session и управляет UserGraph (разделы 6.4, 8.3, 9.1).
 * Сеанс пишет только SessionRepository; здесь графы создаются и закрываются по его потоку.
 * В приложении scope работает на главном потоке: close() очищает ViewModelStore на том же
 * потоке, что и композиция, а новое состояние она прочитает уже после очистки
 */
class SessionManager(
    private val scope: CoroutineScope,
    private val sessions: SessionRepository,
    private val createGraph: (Session) -> UserGraph,
) {

    private val mutableState = MutableStateFlow<SessionState>(value = SessionState.Restoring)

    val state: StateFlow<SessionState> = mutableState.asStateFlow()

    /**
     * Запускает слежение за потоком сеанса. Выход идёт через SessionRepository.logout():
     * состояние станет LoggedOut, когда DataStore очищен и поток сеанса выдал null
     */
    fun start(): Job = scope.launch {
        sessions.session.distinctUntilChanged().collect { session -> onSession(session = session) }
    }

    private fun onSession(session: Session?) {
        // Старый граф закрывается до публикации нового состояния: опрос и ViewModel
        // прошлого пользователя не переживают смену сеанса (П3, П5)
        (mutableState.value as? SessionState.LoggedIn)?.graph?.close()

        mutableState.value = if (session == null) {
            SessionState.LoggedOut
        } else {
            SessionState.LoggedIn(graph = createGraph(session))
        }
    }
}
