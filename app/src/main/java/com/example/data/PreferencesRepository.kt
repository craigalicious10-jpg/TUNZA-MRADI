// © 2026 Craig. All rights reserved.
package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.tunzaPrefsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "tunza_mradi_prefs"
)

data class LocalSession(
    val userId: String,
    val displayName: String
)

class PreferencesRepository(context: Context) {
    private val dataStore = context.applicationContext.tunzaPrefsDataStore

    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val LOCAL_USER_ID = stringPreferencesKey("active_local_user_id")
        val LOCAL_USER_NAME = stringPreferencesKey("active_local_user_name")
    }

    val languageFlow: Flow<AppLanguage> = dataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val localSessionFlow: Flow<LocalSession?> = dataStore.data.map { prefs ->
        val id = prefs[Keys.LOCAL_USER_ID]
        val name = prefs[Keys.LOCAL_USER_NAME]
        if (!id.isNullOrBlank() && !name.isNullOrBlank()) {
            LocalSession(userId = id, displayName = name)
        } else {
            null
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setLocalSession(session: LocalSession?) {
        dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.LOCAL_USER_ID)
                prefs.remove(Keys.LOCAL_USER_NAME)
            } else {
                prefs[Keys.LOCAL_USER_ID] = session.userId
                prefs[Keys.LOCAL_USER_NAME] = session.displayName
            }
        }
    }
}
