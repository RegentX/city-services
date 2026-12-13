package ru.course.cityservices.domain.usecase

import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.Outcome
import ru.course.cityservices.domain.SessionRepository
import ru.course.cityservices.domain.model.Session

/** Вход: проверка полей и вызов SessionRepository.login(). */
class LoginUseCase(private val sessions: SessionRepository) {

    suspend operator fun invoke(username: String, password: String): Outcome<Session, LoginError> {
        if (username.isBlank() || password.isBlank()) {
            return Outcome.Failure(error = LoginError.EmptyFields)
        }

        return sessions.login(username = username, password = password)
    }
}
