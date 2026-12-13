package ru.course.cityservices.data

import ru.course.cityservices.domain.DataError
import java.io.IOException
import java.net.SocketTimeoutException

/** Сбой сети → тип ошибки. Остальные исключения не перехватываются: это ошибка программы. */
internal fun IOException.toDataError(): DataError = when (this) {
    is SocketTimeoutException -> DataError.Timeout

    else -> DataError.Offline
}
