package ru.course.cityservices

import android.app.Application
import androidx.work.Configuration
import ru.course.cityservices.di.AppGraph

/**
 * Создаёт AppGraph и отдаёт WorkManager свою WorkerFactory (раздел 5.4).
 * Стандартный инициализатор WorkManager отключён в манифесте, поэтому WorkManager
 * создаётся по запросу с этой конфигурацией. Корутины графа стартуют только после записи
 * поля graph: первый вызов WorkManager.getInstance (сверка очереди) читает уже готовое поле
 */
class CityServicesApplication : Application(), Configuration.Provider {

    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()

        graph = AppGraph(app = this)
        graph.start()
    }

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(graph.data.workerFactory)
            .build()
}
