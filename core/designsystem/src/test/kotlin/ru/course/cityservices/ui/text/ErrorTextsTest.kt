package ru.course.cityservices.ui.text

import org.junit.Assert.assertEquals
import org.junit.Test
import ru.course.cityservices.domain.DataError
import ru.course.cityservices.domain.LoginError
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.ValidationError
import ru.course.cityservices.domain.model.DeliveryState

class ErrorTextsTest {

    @Test
    fun `тексты ошибок формы совпадают с прежними`() {
        assertEquals("Комментарий не заполнен", ErrorTexts.validation(ValidationError.COMMENT_EMPTY))
        assertEquals(
            "Комментарий слишком короткий (минимум 10 символов)",
            ErrorTexts.validation(ValidationError.COMMENT_TOO_SHORT),
        )
        assertEquals("Адрес не заполнен", ErrorTexts.validation(ValidationError.ADDRESS_EMPTY))
    }

    @Test
    fun `ошибки входа дают разные тексты (Ф1)`() {
        assertEquals("Введите логин и пароль", ErrorTexts.login(LoginError.EmptyFields))
        assertEquals("Неверное имя пользователя или пароль.", ErrorTexts.login(LoginError.InvalidCredentials))
        assertEquals(
            "Сервер авторизации недоступен. Попробуйте позже.",
            ErrorTexts.login(LoginError.ServerUnavailable),
        )
        assertEquals(
            "Не удалось выполнить вход. Проверьте соединение.",
            ErrorTexts.login(LoginError.Network(error = DataError.Offline)),
        )
    }

    @Test
    fun `ошибки данных дают разные тексты`() {
        val texts = listOf(DataError.Offline, DataError.Timeout, DataError.Contract(detail = "x")).map(ErrorTexts::data)

        assertEquals(texts.size, texts.toSet().size)
        assertEquals("Нет соединения с интернетом", ErrorTexts.data(DataError.Offline))
    }

    @Test
    fun `названия статусов`() {
        assertEquals(
            listOf("Создана", "Принята", "В работе", "Выполнена"),
            RequestStatus.entries.map(StatusTexts::title),
        )
    }

    @Test
    fun `названия состояний доставки`() {
        assertEquals(
            listOf("Ожидает отправки", "Отправлена", "Отклонена"),
            DeliveryState.entries.map(StatusTexts::delivery),
        )
    }
}
