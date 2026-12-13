package ru.course.cityservices.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// Цвета модуля: тема и бейджи статусов берут их отсюда
internal val CityBlue = Color(0xFF2E5FA3)
internal val CitySand = Color(0xFFB4762A)
internal val CityGray = Color(0xFF6B7280)
internal val CityGreen = Color(0xFF3E7D4E)
internal val CityRed = Color(0xFFB3261E)
private val CityBackground = Color(0xFFF6F7F9)

private val LightColors = lightColorScheme(
    primary = CityBlue,
    secondary = CitySand,
    background = CityBackground,
)

@Composable
fun CityServicesTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        content = content,
    )
}
