package ru.course.cityservices.domain

/** Результат операции: значение или типизированная ошибка вместо исключения. */
sealed interface Outcome<out T, out E> {

    data class Success<T>(val value: T) : Outcome<T, Nothing>

    data class Failure<E>(val error: E) : Outcome<Nothing, E>
}
