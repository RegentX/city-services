package ru.course.cityservices.data.sync

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.network.dto.RequestDto

/**
 * Источник ответов сервера о заявках пользователя (ADR-007). Сейчас – опрос, позже – push.
 * Кроме потока updates() источник отдаёт своё состояние и умеет запросить данные вне расписания:
 * эти части RequestSync зависят от способа получения данных
 */
internal interface RequestUpdatesSource {

    /** Состояние получения данных: Running во время запроса, Failed после ошибки сети. */
    val status: StateFlow<SyncStatus>

    /** Поток списков заявок с сервера. Источник работает, пока поток собирают. */
    fun updates(): Flow<List<RequestDto>>

    /** Запросить данные сейчас, вне расписания. Ответ придёт в поток updates(). */
    fun refreshNow()
}
