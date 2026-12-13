package ru.course.cityservices.ui.text

import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.RequestValidator
import ru.course.cityservices.domain.ValidationError

/** Тексты ошибок для пользователя. Слой данных и домен возвращают типы, текст выбирается здесь. */
object ErrorTexts {

    /** Услуги из маршрута карточки нет в загруженном каталоге. */
    const val SERVICE_NOT_FOUND = "Услуга не найдена"

    fun validation(error: ValidationError): String = when (error) {
        ValidationError.COMMENT_EMPTY -> "Комментарий не заполнен"
        ValidationError.COMMENT_TOO_SHORT ->
            "Комментарий слишком короткий (минимум ${RequestValidator.MIN_COMMENT_LENGTH} символов)"

        ValidationError.ADDRESS_EMPTY -> "Адрес не заполнен"
    }

    fun login(error: LoginError): String = when (error) {
        LoginError.EmptyFields -> "Введите логин и пароль"
        LoginError.InvalidCredentials -> "Неверное имя пользователя или пароль."
        LoginError.ServerUnavailable -> "Сервер авторизации недоступен. Попробуйте позже."
        is LoginError.Network -> "Не удалось выполнить вход. Проверьте соединение."
    }

    fun data(error: DataError): String = when (error) {
        DataError.Offline -> "Нет соединения с интернетом"
        DataError.Timeout -> "Сервер не ответил вовремя"
        is DataError.Contract -> "Сервер вернул неожиданные данные"
    }
}
