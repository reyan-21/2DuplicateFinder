package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.ThemeMode
import com.example.model.TwinStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.twinTraceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "twin_trace_prefs"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val MIN_FILE_SIZE_BYTES = longPreferencesKey("min_file_size_bytes")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val SCAN_PHOTOS = booleanPreferencesKey("scan_photos")
        val SCAN_VIDEOS = booleanPreferencesKey("scan_videos")
        val SCAN_AUDIO = booleanPreferencesKey("scan_audio")

        val TOTAL_SPACE_SAVED = longPreferencesKey("total_space_saved_bytes")
        val TOTAL_DUPLICATES_REMOVED = intPreferencesKey("total_duplicates_removed")
        val TOTAL_SCANS_COMPLETED = intPreferencesKey("total_scans_completed")
        val LAST_SCAN_TIMESTAMP = longPreferencesKey("last_scan_timestamp_ms")
        val LAST_SCANNED_FILES = intPreferencesKey("last_scanned_files_count")
        val LAST_DUPLICATES_REMAINING = intPreferencesKey("last_duplicates_remaining")
    }

    val settingsFlow: Flow<AppSettings> = context.twinTraceDataStore.data.map { prefs ->
        AppSettings(
            minFileSizeBytes = prefs[Keys.MIN_FILE_SIZE_BYTES] ?: (10L * 1024L),
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.SYSTEM,
            language = prefs[Keys.LANGUAGE]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() }
                ?: AppLanguage.ENGLISH,
            scanPhotos = prefs[Keys.SCAN_PHOTOS] ?: true,
            scanVideos = prefs[Keys.SCAN_VIDEOS] ?: true,
            scanAudio = prefs[Keys.SCAN_AUDIO] ?: true
        )
    }

    val statsFlow: Flow<TwinStats> = context.twinTraceDataStore.data.map { prefs ->
        TwinStats(
            totalSpaceSavedBytes = prefs[Keys.TOTAL_SPACE_SAVED] ?: 0L,
            totalDuplicatesRemoved = prefs[Keys.TOTAL_DUPLICATES_REMOVED] ?: 0,
            totalScansCompleted = prefs[Keys.TOTAL_SCANS_COMPLETED] ?: 0,
            lastScanTimestampMs = prefs[Keys.LAST_SCAN_TIMESTAMP] ?: 0L,
            lastScannedFilesCount = prefs[Keys.LAST_SCANNED_FILES] ?: 0,
            lastDuplicateFilesRemaining = prefs[Keys.LAST_DUPLICATES_REMAINING] ?: 0
        )
    }

    suspend fun setMinFileSizeBytes(bytes: Long) {
        context.twinTraceDataStore.edit { it[Keys.MIN_FILE_SIZE_BYTES] = bytes.coerceAtLeast(0L) }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.twinTraceDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.twinTraceDataStore.edit { it[Keys.LANGUAGE] = language.name }
    }

    suspend fun setScanCategories(photos: Boolean, videos: Boolean, audio: Boolean) {
        context.twinTraceDataStore.edit {
            it[Keys.SCAN_PHOTOS] = photos
            it[Keys.SCAN_VIDEOS] = videos
            it[Keys.SCAN_AUDIO] = audio
        }
    }

    suspend fun recordScanCompleted(filesScanned: Int, duplicatesRemaining: Int) {
        context.twinTraceDataStore.edit { prefs ->
            prefs[Keys.TOTAL_SCANS_COMPLETED] = (prefs[Keys.TOTAL_SCANS_COMPLETED] ?: 0) + 1
            prefs[Keys.LAST_SCAN_TIMESTAMP] = System.currentTimeMillis()
            prefs[Keys.LAST_SCANNED_FILES] = filesScanned
            prefs[Keys.LAST_DUPLICATES_REMAINING] = duplicatesRemaining
        }
    }

    suspend fun recordDeletion(filesDeleted: Int, bytesFreed: Long, duplicatesRemaining: Int) {
        context.twinTraceDataStore.edit { prefs ->
            prefs[Keys.TOTAL_DUPLICATES_REMOVED] = (prefs[Keys.TOTAL_DUPLICATES_REMOVED] ?: 0) + filesDeleted
            prefs[Keys.TOTAL_SPACE_SAVED] = (prefs[Keys.TOTAL_SPACE_SAVED] ?: 0L) + bytesFreed
            prefs[Keys.LAST_DUPLICATES_REMAINING] = duplicatesRemaining.coerceAtLeast(0)
        }
    }

    suspend fun resetStats() {
        context.twinTraceDataStore.edit { prefs ->
            prefs[Keys.TOTAL_SPACE_SAVED] = 0L
            prefs[Keys.TOTAL_DUPLICATES_REMOVED] = 0
            prefs[Keys.TOTAL_SCANS_COMPLETED] = 0
            prefs[Keys.LAST_SCAN_TIMESTAMP] = 0L
            prefs[Keys.LAST_SCANNED_FILES] = 0
            prefs[Keys.LAST_DUPLICATES_REMAINING] = 0
        }
    }
}
