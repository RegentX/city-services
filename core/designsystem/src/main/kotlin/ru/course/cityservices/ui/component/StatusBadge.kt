package ru.course.cityservices.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.course.cityservices.domain.RequestStatus
import ru.course.cityservices.domain.model.DeliveryState
import ru.course.cityservices.ui.text.StatusTexts
import ru.course.cityservices.ui.theme.CityBlue
import ru.course.cityservices.ui.theme.CityGray
import ru.course.cityservices.ui.theme.CityGreen
import ru.course.cityservices.ui.theme.CityRed
import ru.course.cityservices.ui.theme.CitySand

// Бейдж статуса заявки. Принимает доменный статус: неизвестная строка сервера сюда не доходит,
// её отсекает слой данных (ContractViolation)
@Composable
fun StatusBadge(
    status: RequestStatus,
    modifier: Modifier = Modifier,
) {
    val color = when (status) {
        RequestStatus.CREATED -> CityGray
        RequestStatus.ACCEPTED -> CityBlue
        RequestStatus.IN_PROGRESS -> CitySand
        RequestStatus.DONE -> CityGreen
    }

    Badge(modifier = modifier, text = StatusTexts.title(status = status), color = color)
}

// Пометка доставки заявки: в очереди или отклонена сервером. У доставленной заявки пометки нет
@Composable
fun DeliveryBadge(
    delivery: DeliveryState,
    modifier: Modifier = Modifier,
) {
    val color = when (delivery) {
        DeliveryState.PENDING -> CityGray
        DeliveryState.REJECTED -> CityRed
        DeliveryState.DELIVERED -> return
    }

    Badge(modifier = modifier, text = StatusTexts.delivery(state = delivery), color = color)
}

@Composable
private fun Badge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Text(
        modifier = modifier
            .background(color = color.copy(alpha = 0.15f), shape = RoundedCornerShape(size = 6.dp))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        text = text,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
    )
}
