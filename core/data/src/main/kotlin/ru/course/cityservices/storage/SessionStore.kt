package ru.course.cityservices.storage

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import ru.course.cityservices.domain.model.Session
import ru.course.cityservices.domain.model.UserId
import java.io.IOException

private val Context.sessionStore by preferencesDataStore(name = "session")

/** Хранение сеанса. Интерфейс нужен, чтобы SessionRepositoryImpl проверялся на JVM без DataStore. */
internal interface SessionStorage {

    /** Сохранённый сеанс; null – сеанса нет. */
    val session: Flow<Session?>

    suspend fun save(session: Session)

    suspend fun clear()
}

/** Сеанс в DataStore: userId, username, displayName (раздел 7.3). Пишет только SessionRepositoryImpl. */
internal class SessionStore(private val context: Context) : SessionStorage {

    // Файл сеанса не читается (повреждён, ошибка диска): сеанса нет, пользователь входит заново.
    // Нет любого из трёх ключей – тоже сеанса нет: save() всегда пишет все три
    override val session: Flow<Session?> = context.sessionStore.data
        .catch { error -> if (error is IOException) emit(value = emptyPreferences()) else throw error }
        .map { prefs ->
            val id = prefs[USER_ID]
            val name = prefs[USERNAME]
            val displayName = prefs[DISPLAY_NAME]

            if (id == null || name == null || displayName == null) {
                null
            } else {
                Session(userId = UserId(value = id), username = name, displayName = displayName)
            }
        }

    override suspend fun save(session: Session) {
        context.sessionStore.edit { prefs ->
            prefs[USER_ID] = session.userId.value
            prefs[USERNAME] = session.username
            prefs[DISPLAY_NAME] = session.displayName
        }
    }

    override suspend fun clear() {
        context.sessionStore.edit(transform = MutablePreferences::clear)
    }

    private companion object {

        val USER_ID = longPreferencesKey(name = "user_id")

        val USERNAME = stringPreferencesKey(name = "username")

        val DISPLAY_NAME = stringPreferencesKey(name = "display_name")
    }
}
