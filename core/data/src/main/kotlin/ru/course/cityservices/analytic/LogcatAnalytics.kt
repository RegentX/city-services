package ru.course.cityservices.analytic

import android.util.Log
import ru.course.cityservices.domain.Analytics
import ru.course.cityservices.domain.AnalyticsEvent

// Реализация аналитики для устройства: события пишутся в журнал Android
internal class LogcatAnalytics : Analytics {

    override fun track(event: AnalyticsEvent) {
        Log.d(TAG, event.toString())
    }

    private companion object {

        const val TAG = "CityAnalytics"
    }
}
