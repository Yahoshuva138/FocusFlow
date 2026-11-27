package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.focusFlowDataStore by preferencesDataStore(name = "focusflow_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_mode")

    val themeModeFlow: Flow<ThemeMode> = context.applicationContext.focusFlowDataStore.data
        .map { prefs -> ThemeMode.fromRaw(prefs[themeKey]) }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.applicationContext.focusFlowDataStore.edit { prefs ->
            prefs[themeKey] = mode.name
        }
    }
}
