package com.stenodrop.android.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "stenodrop_settings")

private val LANGUAGE_KEY = stringPreferencesKey("language")
private val TRANSLATE_KEY = booleanPreferencesKey("translate")

data class TranscriptionSettings(
    val language: String = "auto",
    val translate: Boolean = true, // default ON per spec
)

/** Persists language + translate-to-English settings across app restarts (DataStore, per spec screen 2). */
class SettingsRepository(private val context: Context) {

    val settings: Flow<TranscriptionSettings> = context.dataStore.data.map { prefs ->
        TranscriptionSettings(
            language = prefs[LANGUAGE_KEY] ?: "auto",
            translate = prefs[TRANSLATE_KEY] ?: true,
        )
    }

    suspend fun setLanguage(language: String) {
        context.dataStore.edit { it[LANGUAGE_KEY] = language }
    }

    suspend fun setTranslate(translate: Boolean) {
        context.dataStore.edit { it[TRANSLATE_KEY] = translate }
    }
}

/** 19 languages + auto, with Urdu/English pinned to the top per spec. */
val SUPPORTED_LANGUAGES: List<Pair<String, String>> = listOf(
    "auto" to "Auto-detect",
    "ur" to "Urdu",
    "en" to "English",
    "ar" to "Arabic",
    "hi" to "Hindi",
    "fa" to "Persian",
    "fr" to "French",
    "de" to "German",
    "es" to "Spanish",
    "pt" to "Portuguese",
    "ru" to "Russian",
    "tr" to "Turkish",
    "zh" to "Chinese",
    "ja" to "Japanese",
    "ko" to "Korean",
    "it" to "Italian",
    "nl" to "Dutch",
    "pl" to "Polish",
    "bn" to "Bengali",
    "pa" to "Punjabi",
)
