package ru.course.cityservices.domain.model

// Типы идентификаторов: компилятор не даст передать номер услуги вместо номера пользователя

@JvmInline
value class UserId(val value: Long)

@JvmInline
value class ServiceId(val value: Long)

/** Ключ заявки: UUID для заявок с устройства или "server-<номер>" для заявок с сервера. */
@JvmInline
value class RequestId(val value: String)

@JvmInline
value class ServerRequestId(val value: Long)

@JvmInline
value class NotificationId(val value: Long)
