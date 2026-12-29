package com.niclaw.reposttiktok.core.storage

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.niclaw.reposttiktok.core.model.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.settingsStore by preferencesDataStore(name = "repost_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val hashtags = stringPreferencesKey("hashtags_json")
        val caption = stringPreferencesKey("default_caption")
        val insertionMode = stringPreferencesKey("hashtag_insertion_mode")
        val dark = booleanPreferencesKey("dark_theme")
        val bubble = booleanPreferencesKey("floating_bubble_enabled")
        val open = stringPreferencesKey("open_behavior")
        val import = stringPreferencesKey("import_preference")
        val cleanup = booleanPreferencesKey("cleanup_temp_files")
    }

    val settings: Flow<AppSettings> = context.settingsStore.data.map(::read)

    /** Applies the change to the stored value itself, so quick successive edits cannot overwrite each other. */
    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.settingsStore.edit { p -> write(p, transform(read(p))) }
    }

    private fun read(p: Preferences) =
        AppSettings(
            hashtags = decodeHashtags(p[Keys.hashtags].orEmpty()),
            defaultCaption = p[Keys.caption].orEmpty(),
            hashtagInsertionMode = runCatching { HashtagInsertionMode.valueOf(p[Keys.insertionMode] ?: "SEPARATE_EDITABLE_SECTION") }.getOrDefault(HashtagInsertionMode.SEPARATE_EDITABLE_SECTION),
            darkTheme = p[Keys.dark] ?: true,
            floatingBubbleEnabled = p[Keys.bubble] ?: false,
            openBehavior = runCatching { OpenBehavior.valueOf(p[Keys.open] ?: "HOME") }.getOrDefault(OpenBehavior.HOME),
            importPreference = runCatching { ImportPreference.valueOf(p[Keys.import] ?: "ASK_BEFORE_COPY") }.getOrDefault(ImportPreference.ASK_BEFORE_COPY),
            cleanupTemporaryFiles = p[Keys.cleanup] ?: true
        )

    private fun write(p: MutablePreferences, value: AppSettings) {
        p[Keys.hashtags] = encodeHashtags(value.hashtags)
        p[Keys.caption] = value.defaultCaption
        p[Keys.insertionMode] = value.hashtagInsertionMode.name
        p[Keys.dark] = value.darkTheme
        p[Keys.bubble] = value.floatingBubbleEnabled
        p[Keys.open] = value.openBehavior.name
        p[Keys.import] = value.importPreference.name
        p[Keys.cleanup] = value.cleanupTemporaryFiles
    }

    suspend fun reset() = context.settingsStore.edit { it.clear() }

    private fun encodeHashtags(tags: List<Hashtag>) = JSONArray().apply {
        tags.forEach { put(JSONObject().put("text", it.text).put("enabled", it.enabled)) }
    }.toString()

    private fun decodeHashtags(raw: String): List<Hashtag> = runCatching {
        val json = JSONArray(raw)
        (0 until json.length()).map { i ->
            val item = json.getJSONObject(i)
            Hashtag(item.getString("text"), item.optBoolean("enabled", true))
        }
    }.getOrDefault(emptyList())
}
