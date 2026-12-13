package ru.course.cityservices.domain

import kotlinx.coroutines.flow.StateFlow

/** Синхронизация статусов заявок с сервером. Живёт в области сеанса. */
interface RequestSync {

    val status: StateFlow<SyncStatus>

    /** Немедленный опрос сервера вне расписания. */
    fun refreshNow()
}

sealed interface SyncStatus {

    data object Idle : SyncStatus

    data object Running : SyncStatus

    data class Failed(val error: DataError) : SyncStatus
}
