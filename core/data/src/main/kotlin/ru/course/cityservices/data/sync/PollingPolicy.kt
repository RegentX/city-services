package ru.course.cityservices.data.sync

import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.StatusRules
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.storage.RequestEntity
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Правила опроса из таблицы 3.1 ADR-007. Чистые функции без времени и корутин:
 * цикл опроса в PollingUpdatesSource спрашивает у политики, можно ли опрашивать и сколько ждать
 */
internal class PollingPolicy(
    val interval: Duration = 30.seconds,
    val maxPause: Duration = 5.minutes,
) {

    /** Опрос по расписанию идёт, только когда приложение видно и есть незавершённые заявки. */
    fun shouldPoll(isAppVisible: Boolean, hasActiveRequests: Boolean): Boolean = isAppVisible && hasActiveRequests

    /**
     * Пауза до следующего опроса. Каждая ошибка подряд удваивает интервал, но не больше maxPause.
     * failures = 0 – последний опрос успешен
     */
    fun pauseAfter(failures: Int): Duration {
        var pause = interval
        repeat(times = failures) {
            pause = (pause * 2).coerceAtMost(maximumValue = maxPause)
        }

        return pause
    }
}

/**
 * Заявка ждёт смены статуса: статус CREATED, ACCEPTED или IN_PROGRESS.
 * Отклонённая заявка (REJECTED) сервером не принята, её статус не изменится – опрос ради неё не нужен
 */
internal fun RequestEntity.isAwaitingStatus(): Boolean {
    if (delivery == DeliveryState.REJECTED.name) {
        return false
    }
    val current = RequestStatus.fromName(name = status) ?: return false

    return !StatusRules.isTerminal(status = current)
}
