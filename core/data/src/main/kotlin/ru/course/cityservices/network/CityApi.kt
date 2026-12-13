package ru.course.cityservices.network

import ru.course.cityservices.network.dto.AuthDto
import ru.course.cityservices.network.dto.CreateRequestDto
import ru.course.cityservices.network.dto.RequestDto
import ru.course.cityservices.network.dto.ServiceDto

// Граница сети (раздел 6.2 документа этапа 3). Наружу из :core:data выходят только доменные модели:
// DTO переводятся преобразователями NetworkMappers
internal interface CityApi {

    suspend fun login(username: String, password: String): AuthDto

    suspend fun getServices(): List<ServiceDto>

    suspend fun getRequests(userId: Long): List<RequestDto>

    /**
     * Создаёт заявку. Ключ идемпотентности – body.clientRequestId: повтор с тем же ключом
     * возвращает уже созданную заявку. Отказ сервера – ApiError.Rejected, сбой сети – IOException
     */
    suspend fun createRequest(body: CreateRequestDto): RequestDto
}
