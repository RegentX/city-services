package ru.course.cityservices.data.sync

import kotlinx.coroutines.async
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.selects.select
import ru.course.cityservices.data.toDataError
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.UserId
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.dto.RequestDto
import java.io.IOException
import kotlin.time.ComparableTimeMark
import kotlin.time.Duration
import kotlin.time.TimeSource

/**
 * Опрос CityApi.getRequests по правилам PollingPolicy (таблица 3.1 ADR-007).
 *
 * Расписание: опрос, когда приложение видно, есть незавершённые заявки и пауза прошла.
 * Пауза отсчитывается от прошлого опроса, поэтому при возврате приложения на экран
 * после паузы опрос идёт сразу. refreshNow() опрашивает немедленно при любых условиях.
 * Время берётся из timeSource: тесты подставляют виртуальное время
 */
internal class PollingUpdatesSource(
    private val api: CityApi,
    private val userId: UserId,
    private val isAppVisible: Flow<Boolean>,
    private val hasActiveRequests: Flow<Boolean>,
    private val policy: PollingPolicy = PollingPolicy(),
    private val timeSource: TimeSource.WithComparableMarks = TimeSource.Monotonic,
) : RequestUpdatesSource {

    private val mutableStatus = MutableStateFlow<SyncStatus>(value = SyncStatus.Idle)

    // CONFLATED: несколько нажатий подряд дают один внеочередной опрос
    private val refreshRequests = Channel<Unit>(capacity = Channel.CONFLATED)

    override val status: StateFlow<SyncStatus> = mutableStatus.asStateFlow()

    override fun refreshNow() {
        refreshRequests.trySend(element = Unit)
    }

    override fun updates(): Flow<List<RequestDto>> = flow {
        var failures = 0
        var lastPollAt: ComparableTimeMark? = null

        while (true) {
            awaitTurn(lastPollAt = lastPollAt, pause = policy.pauseAfter(failures = failures))

            mutableStatus.value = SyncStatus.Running
            lastPollAt = timeSource.markNow()
            val response = try {
                api.getRequests(userId = userId.value)
            } catch (error: IOException) {
                failures++
                mutableStatus.value = SyncStatus.Failed(error = error.toDataError())
                null
            }

            if (response != null) {
                failures = 0
                mutableStatus.value = SyncStatus.Idle
                emit(value = response)
            }
        }
    }

    /** Ждёт внеочередного запроса или опроса по расписанию – что наступит раньше. */
    private suspend fun awaitTurn(lastPollAt: ComparableTimeMark?, pause: Duration) = coroutineScope {
        val scheduled = async { awaitSchedule(lastPollAt = lastPollAt, pause = pause) }

        select {
            refreshRequests.onReceive { }
            scheduled.onAwait { }
        }
        scheduled.cancel()
        // Запрос, пришедший во время ожидания по расписанию, уже выполнен этим опросом
        refreshRequests.tryReceive()
    }

    /**
     * Ждёт, пока условия политики выполнены и пауза с прошлого опроса прошла.
     * Если условия нарушились во время паузы, ожидание начинается заново
     */
    private suspend fun awaitSchedule(lastPollAt: ComparableTimeMark?, pause: Duration) {
        combine(isAppVisible, hasActiveRequests) { visible, active ->
            policy.shouldPoll(isAppVisible = visible, hasActiveRequests = active)
        }
            .distinctUntilChanged()
            .transformLatest { allowed ->
                if (allowed) {
                    val elapsed = lastPollAt?.elapsedNow() ?: pause
                    delay(duration = (pause - elapsed).coerceAtLeast(minimumValue = Duration.ZERO))
                    emit(value = Unit)
                }
            }
            .first()
    }
}
