package ru.course.cityservices.di

/** Состояние сеанса (раздел 8.3). Корень приложения выбирает набор экранов по нему. */
sealed interface SessionState {

    /** DataStore ещё не прочитан. */
    data object Restoring : SessionState

    data object LoggedOut : SessionState

    data class LoggedIn(val graph: UserGraph) : SessionState
}
