package ru.course.cityservices.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RequestValidatorTest {

    private val validComment = "Яма перед подъездом, примерно 30 см."
    private val validAddress = "ул. Ленина, 1"

    @Test
    fun `пустой комментарий отклоняется`() {
        assertEquals(ValidationError.COMMENT_EMPTY, RequestValidator.validateComment("   "))
    }

    @Test
    fun `короткий комментарий отклоняется`() {
        assertEquals(ValidationError.COMMENT_TOO_SHORT, RequestValidator.validateComment("яма"))
    }

    @Test
    fun `достаточный комментарий принимается`() {
        assertNull(RequestValidator.validateComment(validComment))
    }

    @Test
    fun `пустой адрес отклоняется`() {
        assertEquals(ValidationError.ADDRESS_EMPTY, RequestValidator.validateAddress(" "))
    }

    @Test
    fun `полная проверка находит пустой адрес при верном комментарии`() {
        assertEquals(
            listOf(ValidationError.ADDRESS_EMPTY),
            RequestValidator.validate(comment = validComment, address = ""),
        )
    }

    @Test
    fun `полная проверка возвращает ошибки комментария и адреса сразу`() {
        assertEquals(
            listOf(ValidationError.COMMENT_EMPTY, ValidationError.ADDRESS_EMPTY),
            RequestValidator.validate(comment = "", address = ""),
        )
        assertEquals(
            listOf(ValidationError.COMMENT_TOO_SHORT, ValidationError.ADDRESS_EMPTY),
            RequestValidator.validate(comment = "яма", address = " "),
        )
    }

    @Test
    fun `верная заявка проходит проверку`() {
        assertEquals(
            emptyList<ValidationError>(),
            RequestValidator.validate(comment = validComment, address = validAddress),
        )
    }

    @Test
    fun `граница длины комментария - 9 символов отклоняются, 10 принимаются`() {
        assertEquals(ValidationError.COMMENT_TOO_SHORT, RequestValidator.validateComment("a".repeat(n = 9)))
        assertNull(RequestValidator.validateComment("a".repeat(n = RequestValidator.MIN_COMMENT_LENGTH)))
    }

    @Test
    fun `пробелы по краям не считаются в длину комментария`() {
        // Длина 11 с пробелами, без пробелов – 3
        assertEquals(ValidationError.COMMENT_TOO_SHORT, RequestValidator.validateComment("   яма     "))
        assertNull(RequestValidator.validateComment("  " + "a".repeat(n = 10) + "  "))
    }
}
