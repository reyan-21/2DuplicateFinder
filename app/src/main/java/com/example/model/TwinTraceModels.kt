package com.example.model

import android.net.Uri

enum class MediaCategory {
    PHOTO,
    VIDEO,
    AUDIO
}

enum class ResultsFilter {
    ALL,
    PHOTO,
    VIDEO,
    AUDIO
}

enum class SortOrder {
    LARGEST_SPACE,
    MOST_COPIES,
    NEWEST
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AppLanguage {
    ENGLISH,
    HINDI
}

enum class AppTab {
    HOME,
    RESULTS,
    SETTINGS
}

enum class ScanPhase {
    IDLE,
    INDEXING_PHOTOS,
    INDEXING_VIDEOS,
    INDEXING_AUDIO,
    INDEXING_FOLDER,
    GROUPING_BY_SIZE,
    HASHING_CANDIDATES,
    COMPLETED,
    CANCELLED,
    ERROR
}

enum class BestKeepReason {
    HIGHEST_QUALITY_AND_OLDEST,
    ORIGINAL_CAMERA_AND_OLDEST,
    OLDEST_COPY,
    CLEANEST_FILENAME
}

data class MediaFile(
    val id: String,
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val dateAddedSeconds: Long,
    val dateModifiedSeconds: Long,
    val relativePath: String,
    val mimeType: String,
    val category: MediaCategory,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val isSafDocument: Boolean = false
) {
    val effectiveTimestampSeconds: Long
        get() = when {
            dateModifiedSeconds > 0L && dateAddedSeconds > 0L -> minOf(dateModifiedSeconds, dateAddedSeconds)
            dateModifiedSeconds > 0L -> dateModifiedSeconds
            else -> dateAddedSeconds
        }

    val pixelCount: Long
        get() = width.toLong() * height.toLong()
}

data class DuplicateGroup(
    val groupId: String,
    val hashHex: String,
    val sizeBytes: Long,
    val category: MediaCategory,
    val files: List<MediaFile>,
    val bestToKeepId: String,
    val bestKeepReason: BestKeepReason
) {
    val duplicateCount: Int get() = (files.size - 1).coerceAtLeast(0)
    val recoverableBytes: Long get() = sizeBytes * duplicateCount
    val shortHash: String get() = hashHex.take(10)
    val latestTimestampSeconds: Long get() = files.maxOfOrNull { it.effectiveTimestampSeconds } ?: 0L
}

data class ScanProgress(
    val phase: ScanPhase = ScanPhase.IDLE,
    val filesScanned: Int = 0,
    val sizeCandidatesCount: Int = 0,
    val filesHashed: Int = 0,
    val duplicatesFound: Int = 0,
    val duplicateGroupsFound: Int = 0,
    val spaceRecoverableBytes: Long = 0L,
    val currentFileName: String = "",
    val errorMessage: String? = null
) {
    val isScanning: Boolean
        get() = phase == ScanPhase.INDEXING_PHOTOS ||
            phase == ScanPhase.INDEXING_VIDEOS ||
            phase == ScanPhase.INDEXING_AUDIO ||
            phase == ScanPhase.INDEXING_FOLDER ||
            phase == ScanPhase.GROUPING_BY_SIZE ||
            phase == ScanPhase.HASHING_CANDIDATES

    val hashProgressFraction: Float
        get() = if (sizeCandidatesCount > 0) {
            (filesHashed.toFloat() / sizeCandidatesCount.toFloat()).coerceIn(0f, 1f)
        } else 0f
}

data class AppSettings(
    val minFileSizeBytes: Long = 10L * 1024L, // 10 KB default
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val scanPhotos: Boolean = true,
    val scanVideos: Boolean = true,
    val scanAudio: Boolean = true
)

data class TwinStats(
    val totalSpaceSavedBytes: Long = 0L,
    val totalDuplicatesRemoved: Int = 0,
    val totalScansCompleted: Int = 0,
    val lastScanTimestampMs: Long = 0L,
    val lastScannedFilesCount: Int = 0,
    val lastDuplicateFilesRemaining: Int = 0
)

data class DeviceStorageInfo(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val freeBytes: Long = 0L
) {
    val usedFraction: Float
        get() = if (totalBytes > 0L) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

data class PermissionState(
    val hasFullMediaAccess: Boolean = false,
    val hasPartialMediaAccess: Boolean = false,
    val hasAskedBefore: Boolean = false,
    val isPermanentlyDenied: Boolean = false
) {
    val canScanMediaStore: Boolean get() = hasFullMediaAccess || hasPartialMediaAccess
}
