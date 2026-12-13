package ru.course.cityservices.feature.requests

import kotlinx.coroutines.flow.MutableStateFlow
import ru.course.cityservices.domain.RequestRepository
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.RequestSync
import ru.course.cityservices.domain.SyncStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.domain.model.RequestDraft
import ru.course.cityservices.domain.model.RequestId
import ru.course.cityservices.domain.model.ServerRequestId
import ru.course.cityservices.domain.model.ServiceId
import ru.course.cityservices.domain.model.ServiceRequest
import kotlin.time.Instant

// Фейки для JVM-тестов экрана заявок

fun request(
    id: String,
    createdAtSeconds: Long,
    status: RequestStatus = RequestStatus.CREATED,
    delivery: DeliveryState = DeliveryState.DELIVERED,
    rejectReason: String? = null,
): ServiceRequest = ServiceRequest(
    id = RequestId(value = id),
    serverId = if (delivery == DeliveryState.DELIVERED) ServerRequestId(value = createdAtSeconds) else null,
    serviceId = ServiceId(value = 1),
    comment = "Не горит фонарь у дома",
    address = "Ленина, 1",
    createdAt = Instant.fromEpochSeconds(epochSeconds = createdAtSeconds),
    status = status,
    delivery = delivery,
    rejectReason = rejectReason,
)

/** Хранилище заявок с управляемым потоком. */
class FakeRequests(initial: List<ServiceRequest> = emptyList()) : RequestRepository {

    val requests = MutableStateFlow(value = initial)

    override fun observeMine() = requests

    override suspend fun enqueue(draft: RequestDraft): RequestId = RequestId(value = "req-1")
}

class FakeSync(initial: SyncStatus = SyncStatus.Idle) : RequestSync {

    override val status = MutableStateFlow(value = initial)

    var refreshCalls = 0

    override fun refreshNow() {
        refreshCalls++
    }
}
