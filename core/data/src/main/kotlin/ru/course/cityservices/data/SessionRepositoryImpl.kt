package ru.course.cityservices.data

import kotlinx.coroutines.flow.Flow
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.network.CityApi
import ru.course.cityservices.network.toSession
import ru.course.cityservices.storage.SessionStorage
import java.io.IOException

/** Вход через CityApi, сеанс в DataStore, выход. Единственный, кто пишет сеанс (ADR-003). */
internal class SessionRepositoryImpl(
    private val api: CityApi,
    private val storage: SessionStorage,
    private val analytics: Analytics,
) : SessionRepository {

    override val session: Flow<Session?> = storage.session

    override suspend fun login(username: String, password: String): Outcome<Session, LoginError> {
        // Ошибка записи DataStore – тоже IOException: вход не удался, форма получает ошибку
        val outcome = try {
            api.login(username = username, password = password).toSession(username = username).also { result ->
                if (result is Outcome.Success) storage.save(session = result.value)
            }
        } catch (exception: IOException) {
            Outcome.Failure(error = LoginError.Network(error = exception.toDataError()))
        }

        when (outcome) {
            is Outcome.Success -> analytics.track(event = AnalyticsEvent.LoginSucceeded(userId = outcome.value.userId))

            is Outcome.Failure -> analytics.track(event = AnalyticsEvent.LoginFailed)
        }

        return outcome
    }

    override suspend fun logout() {
        storage.clear()
    }
}
