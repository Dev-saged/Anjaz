package com.anjaz.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.anjaz.app.domain.Profile
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.sessionStore by preferencesDataStore("session")

@Singleton
class SessionStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val key = stringPreferencesKey("profile")
    private val lastUidKey = stringPreferencesKey("lastUid")
    private val json = Json { ignoreUnknownKeys = true }

    val profile: Flow<Profile?> = context.sessionStore.data.map { p ->
        p[key]?.let { runCatching { json.decodeFromString<Profile>(it) }.getOrNull() }
    }

    suspend fun save(profile: Profile) {
        context.sessionStore.edit { it[key] = json.encodeToString(profile); it[lastUidKey] = profile.uid }
    }

    /** تعديل ذري للجلسة نفسها: لا يكتب فوق جلسة أُغلقت أو تبدّل صاحبها. */
    suspend fun update(uid: String, change: (Profile) -> Profile) {
        context.sessionStore.edit { p ->
            val cur = p[key]?.let { runCatching { json.decodeFromString<Profile>(it) }.getOrNull() } ?: return@edit
            if (cur.uid == uid) p[key] = json.encodeToString(change(cur))
        }
    }

    /** صاحب البيانات المحلية الحالية، ويبقى بعد تسجيل الخروج. */
    suspend fun lastUid(): String? = context.sessionStore.data.first()[lastUidKey]

    suspend fun clear() {
        // من رقّى التطبيق وهو داخل لا يملك lastUid بعد؛ يُحفظ قبل الخروج حتى لا تُمسح عملياته عند عودته
        context.sessionStore.edit { p ->
            p[key]?.let { runCatching { json.decodeFromString<Profile>(it) }.getOrNull() }?.let { p[lastUidKey] = it.uid }
            p.remove(key)
        }
    }
}
