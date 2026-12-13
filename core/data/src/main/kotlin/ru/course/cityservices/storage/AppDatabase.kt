package ru.course.cityservices.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// Версия 2: таблицы requests и notifications (раздел 7.3). База содержит только копию данных
// сервера и очередь, поэтому при смене версии она пересоздаётся без миграции (ADR-006)
@Database(
    entities = [RequestEntity::class, NotificationEntity::class],
    version = 2,
    exportSchema = false,
)
internal abstract class AppDatabase : RoomDatabase() {

    abstract fun requestDao(): RequestDao

    abstract fun notificationDao(): NotificationDao

    companion object {

        const val NAME = "city-services.db"

        fun create(context: Context): AppDatabase = Room
            .databaseBuilder(
                context = context.applicationContext,
                klass = AppDatabase::class.java,
                name = NAME,
            )
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()
    }
}
