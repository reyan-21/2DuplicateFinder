package com.example.scanner

import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.example.model.AppSettings
import com.example.model.BestKeepReason
import com.example.model.DeviceStorageInfo
import com.example.model.DuplicateGroup
import com.example.model.MediaCategory
import com.example.model.MediaFile
import com.example.model.ScanPhase
import com.example.model.ScanProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.security.MessageDigest

class DuplicateScanner(private val context: Context) {

    private val resolver: ContentResolver = context.contentResolver

    fun getDeviceStorageInfo(): DeviceStorageInfo {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            DeviceStorageInfo(totalBytes = total, usedBytes = used, freeBytes = free)
        } catch (_: Exception) {
            DeviceStorageInfo()
        }
    }

    /**
     * Scans MediaStore for Photos, Videos, and Audio.
     * Stage 1: Collect metadata & group by exact byte size.
     * Stage 2: Fast partial pre-hash + full streaming SHA-256 verification.
     */
    suspend fun scanMediaStore(
        settings: AppSettings,
        onProgress: (ScanProgress) -> Unit
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<MediaFile>()

        if (settings.scanPhotos) {
            currentCoroutineContext().ensureActive()
            queryMediaCollection(
                collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                category = MediaCategory.PHOTO,
                minSizeBytes = settings.minFileSizeBytes,
                phase = ScanPhase.INDEXING_PHOTOS,
                outList = collected,
                onProgress = onProgress
            )
        }

        if (settings.scanVideos) {
            currentCoroutineContext().ensureActive()
            queryMediaCollection(
                collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                category = MediaCategory.VIDEO,
                minSizeBytes = settings.minFileSizeBytes,
                phase = ScanPhase.INDEXING_VIDEOS,
                outList = collected,
                onProgress = onProgress
            )
        }

        if (settings.scanAudio) {
            currentCoroutineContext().ensureActive()
            queryMediaCollection(
                collectionUri = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                category = MediaCategory.AUDIO,
                minSizeBytes = settings.minFileSizeBytes,
                phase = ScanPhase.INDEXING_AUDIO,
                outList = collected,
                onProgress = onProgress
            )
        }

        findDuplicatesBySizeAndSha256(collected, onProgress)
    }

    /**
     * Scans a user-chosen Storage Access Framework (SAF) directory tree recursively.
     */
    suspend fun scanSafFolder(
        treeUri: Uri,
        settings: AppSettings,
        onProgress: (ScanProgress) -> Unit
    ): List<DuplicateGroup> = withContext(Dispatchers.IO) {
        val collected = mutableListOf<MediaFile>()
        val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)

        val stack = ArrayDeque<Pair<String, String>>()
        stack.addLast(rootDocId to rootDocId.substringAfterLast(':', "Selected Folder"))

        while (stack.isNotEmpty()) {
            currentCoroutineContext().ensureActive()
            val (parentDocId, displayFolder) = stack.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)

            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED
            )

            try {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val sizeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
                    val modIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

                    while (cursor.moveToNext()) {
                        currentCoroutineContext().ensureActive()
                        val docId = if (idIdx >= 0) cursor.getString(idIdx) else continue
                        val name = if (nameIdx >= 0) cursor.getString(nameIdx) ?: "Unnamed" else "Unnamed"
                        val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx) ?: "" else ""
                        val size = if (sizeIdx >= 0) cursor.getLong(sizeIdx) else 0L
                        val modMs = if (modIdx >= 0) cursor.getLong(modIdx) else 0L

                        if (mime == DocumentsContract.Document.MIME_TYPE_DIR) {
                            val subPath = if (displayFolder.isEmpty()) name else "$displayFolder/$name"
                            stack.addLast(docId to subPath)
                        } else {
                            val category = mimeToCategory(mime, name) ?: continue
                            val included = when (category) {
                                MediaCategory.PHOTO -> settings.scanPhotos
                                MediaCategory.VIDEO -> settings.scanVideos
                                MediaCategory.AUDIO -> settings.scanAudio
                            }
                            if (!included || size <= 0L || size < settings.minFileSizeBytes) continue

                            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                            collected.add(
                                MediaFile(
                                    id = "saf:$docId",
                                    uri = docUri,
                                    displayName = name,
                                    sizeBytes = size,
                                    dateAddedSeconds = modMs / 1000L,
                                    dateModifiedSeconds = modMs / 1000L,
                                    relativePath = displayFolder,
                                    mimeType = mime,
                                    category = category,
                                    isSafDocument = true
                                )
                            )

                            if (collected.size % 8 == 0 || collected.size == 1) {
                                onProgress(
                                    ScanProgress(
                                        phase = ScanPhase.INDEXING_FOLDER,
                                        filesScanned = collected.size,
                                        currentFileName = name
                                    )
                                )
                            }
                        }
                    }
                }
            } catch (_: SecurityException) {
                // Skip unreadable subfolder gracefully
            } catch (_: Exception) {
                // Skip malformed document entry gracefully
            }
        }

        findDuplicatesBySizeAndSha256(collected, onProgress)
    }

    private suspend fun queryMediaCollection(
        collectionUri: Uri,
        category: MediaCategory,
        minSizeBytes: Long,
        phase: ScanPhase,
        outList: MutableList<MediaFile>,
        onProgress: (ScanProgress) -> Unit
    ) {
        val projection = mutableListOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_ADDED,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            projection.add(MediaStore.MediaColumns.RELATIVE_PATH)
        } else {
            @Suppress("DEPRECATION")
            projection.add(MediaStore.MediaColumns.DATA)
        }

        if (category == MediaCategory.PHOTO || category == MediaCategory.VIDEO) {
            projection.add(MediaStore.MediaColumns.WIDTH)
            projection.add(MediaStore.MediaColumns.HEIGHT)
        }
        if (category == MediaCategory.VIDEO || category == MediaCategory.AUDIO) {
            projection.add(MediaStore.MediaColumns.DURATION)
        }

        val selection = "${MediaStore.MediaColumns.SIZE} >= ?"
        val selectionArgs = arrayOf(maxOf(1L, minSizeBytes).toString())

        try {
            resolver.query(
                collectionUri,
                projection.toTypedArray(),
                selection,
                selectionArgs,
                "${MediaStore.MediaColumns.SIZE} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.MediaColumns.SIZE)
                val addedCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_ADDED)
                val modCol = cursor.getColumnIndex(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndex(MediaStore.MediaColumns.MIME_TYPE)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.MediaColumns.RELATIVE_PATH)
                } else {
                    @Suppress("DEPRECATION")
                    cursor.getColumnIndex(MediaStore.MediaColumns.DATA)
                }
                val widthCol = cursor.getColumnIndex(MediaStore.MediaColumns.WIDTH)
                val heightCol = cursor.getColumnIndex(MediaStore.MediaColumns.HEIGHT)
                val durationCol = cursor.getColumnIndex(MediaStore.MediaColumns.DURATION)

                var countSinceUpdate = 0
                while (cursor.moveToNext()) {
                    currentCoroutineContext().ensureActive()
                    val rowId = cursor.getLong(idCol)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    if (size <= 0L || size < minSizeBytes) continue

                    val name = if (nameCol >= 0) cursor.getString(nameCol) ?: "file_$rowId" else "file_$rowId"
                    val added = if (addedCol >= 0) cursor.getLong(addedCol) else 0L
                    val modified = if (modCol >= 0) cursor.getLong(modCol) else 0L
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                    val rawPath = if (pathCol >= 0) cursor.getString(pathCol) ?: "" else ""
                    val cleanPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        rawPath.trimEnd('/')
                    } else {
                        rawPath.substringBeforeLast('/', "")
                            .removePrefix("/storage/emulated/0/")
                            .removePrefix("/storage/emulated/0")
                    }.ifBlank { category.name.lowercase().replaceFirstChar { it.uppercase() } }

                    val width = if (widthCol >= 0) cursor.getInt(widthCol) else 0
                    val height = if (heightCol >= 0) cursor.getInt(heightCol) else 0
                    val duration = if (durationCol >= 0) cursor.getLong(durationCol) else 0L

                    val contentUri = ContentUris.withAppendedId(collectionUri, rowId)
                    outList.add(
                        MediaFile(
                            id = "${category.name}:$rowId",
                            uri = contentUri,
                            displayName = name,
                            sizeBytes = size,
                            dateAddedSeconds = added,
                            dateModifiedSeconds = modified,
                            relativePath = cleanPath,
                            mimeType = mime,
                            category = category,
                            width = width,
                            height = height,
                            durationMs = duration,
                            isSafDocument = false
                        )
                    )

                    countSinceUpdate++
                    if (countSinceUpdate >= 12 || outList.size == 1) {
                        countSinceUpdate = 0
                        onProgress(
                            ScanProgress(
                                phase = phase,
                                filesScanned = outList.size,
                                currentFileName = name
                            )
                        )
                    }
                }
            }
        } catch (_: SecurityException) {
            // Skip category if individual permission wasn't granted (e.g., audio denied while photos granted)
        }
    }

    private suspend fun findDuplicatesBySizeAndSha256(
        allFiles: List<MediaFile>,
        onProgress: (ScanProgress) -> Unit
    ): List<DuplicateGroup> {
        val totalScanned = allFiles.size

        onProgress(
            ScanProgress(
                phase = ScanPhase.GROUPING_BY_SIZE,
                filesScanned = totalScanned,
                currentFileName = ""
            )
        )

        // Stage 1: Group by exact byte size
        val sizeBuckets = allFiles
            .groupBy { it.sizeBytes }
            .filterValues { it.size > 1 }

        val candidateCount = sizeBuckets.values.sumOf { it.size }
        if (candidateCount == 0) {
            onProgress(
                ScanProgress(
                    phase = ScanPhase.COMPLETED,
                    filesScanned = totalScanned,
                    sizeCandidatesCount = 0,
                    filesHashed = 0,
                    duplicatesFound = 0,
                    duplicateGroupsFound = 0,
                    spaceRecoverableBytes = 0L
                )
            )
            return emptyList()
        }

        // Stage 2: Fast head+tail pre-hash then full SHA-256 verification
        val duplicateGroups = mutableListOf<DuplicateGroup>()
        var hashedSoFar = 0
        var totalDuplicatesFound = 0
        var totalRecoverableBytes = 0L

        // Process largest buckets first so user sees biggest space savings immediately
        val sortedBuckets = sizeBuckets.entries.sortedByDescending { it.key * (it.value.size - 1) }

        for ((sizeBytes, bucketFiles) in sortedBuckets) {
            currentCoroutineContext().ensureActive()

            // Quick 64 KB sample pre-hash for files > 128 KB to avoid full hashing non-duplicates
            val preGroups: Map<String, List<MediaFile>> = if (sizeBytes > 131_072L) {
                val map = LinkedHashMap<String, MutableList<MediaFile>>()
                for (file in bucketFiles) {
                    currentCoroutineContext().ensureActive()
                    val quickHash = computePartialSha256(file.uri)
                    if (quickHash != null) {
                        map.getOrPut(quickHash) { mutableListOf() }.add(file)
                    }
                }
                map.filterValues { it.size > 1 }
            } else {
                mapOf("direct" to bucketFiles)
            }

            // Count skipped non-matching files toward progress cleanly
            val matchedForFullHash = preGroups.values.sumOf { it.size }
            val skippedByPreHash = (bucketFiles.size - matchedForFullHash).coerceAtLeast(0)
            hashedSoFar += skippedByPreHash

            for ((_, candidates) in preGroups) {
                val fullHashBuckets = LinkedHashMap<String, MutableList<MediaFile>>()
                for (file in candidates) {
                    currentCoroutineContext().ensureActive()
                    val sha256 = computeFullSha256(file.uri)
                    hashedSoFar++
                    if (sha256 != null) {
                        fullHashBuckets.getOrPut(sha256) { mutableListOf() }.add(file)
                    }

                    onProgress(
                        ScanProgress(
                            phase = ScanPhase.HASHING_CANDIDATES,
                            filesScanned = totalScanned,
                            sizeCandidatesCount = candidateCount,
                            filesHashed = hashedSoFar.coerceAtMost(candidateCount),
                            duplicatesFound = totalDuplicatesFound,
                            duplicateGroupsFound = duplicateGroups.size,
                            spaceRecoverableBytes = totalRecoverableBytes,
                            currentFileName = file.displayName
                        )
                    )
                }

                for ((hashHex, identicalFiles) in fullHashBuckets) {
                    if (identicalFiles.size > 1) {
                        val (orderedFiles, bestId, reason) = rankBestToKeep(identicalFiles)
                        val group = DuplicateGroup(
                            groupId = "${sizeBytes}_$hashHex",
                            hashHex = hashHex,
                            sizeBytes = sizeBytes,
                            category = orderedFiles.first().category,
                            files = orderedFiles,
                            bestToKeepId = bestId,
                            bestKeepReason = reason
                        )
                        duplicateGroups.add(group)
                        totalDuplicatesFound += group.duplicateCount
                        totalRecoverableBytes += group.recoverableBytes

                        onProgress(
                            ScanProgress(
                                phase = ScanPhase.HASHING_CANDIDATES,
                                filesScanned = totalScanned,
                                sizeCandidatesCount = candidateCount,
                                filesHashed = hashedSoFar.coerceAtMost(candidateCount),
                                duplicatesFound = totalDuplicatesFound,
                                duplicateGroupsFound = duplicateGroups.size,
                                spaceRecoverableBytes = totalRecoverableBytes,
                                currentFileName = orderedFiles.first().displayName
                            )
                        )
                    }
                }
            }
        }

        val sortedGroups = duplicateGroups.sortedByDescending { it.recoverableBytes }
        onProgress(
            ScanProgress(
                phase = ScanPhase.COMPLETED,
                filesScanned = totalScanned,
                sizeCandidatesCount = candidateCount,
                filesHashed = candidateCount,
                duplicatesFound = totalDuplicatesFound,
                duplicateGroupsFound = sortedGroups.size,
                spaceRecoverableBytes = totalRecoverableBytes
            )
        )
        return sortedGroups
    }

    /**
     * "Best to Keep" engine:
     * 1) Highest resolution/quality metadata (if any differs)
     * 2) Original folder preference (Camera/DCIM/Pictures/Music over WhatsApp/Downloads/Screenshots)
     * 3) Oldest capture/modification timestamp
     * 4) Cleanest original filename (no " (1)", "-copy", "_1" suffix)
     */
    private fun rankBestToKeep(files: List<MediaFile>): Triple<List<MediaFile>, String, BestKeepReason> {
        val maxPixels = files.maxOfOrNull { it.pixelCount } ?: 0L
        val minPixels = files.minOfOrNull { it.pixelCount } ?: 0L
        val hasQualityDiff = maxPixels > minPixels

        val comparator = compareByDescending<MediaFile> { it.pixelCount }
            .thenByDescending { folderPriorityScore(it.relativePath) }
            .thenBy { if (it.effectiveTimestampSeconds > 0L) it.effectiveTimestampSeconds else Long.MAX_VALUE }
            .thenBy { if (hasDuplicateSuffix(it.displayName)) 1 else 0 }
            .thenBy { it.displayName.length }
            .thenBy { it.displayName }

        val sorted = files.sortedWith(comparator)
        val best = sorted.first()
        val second = sorted.getOrNull(1)

        val reason = when {
            hasQualityDiff && best.pixelCount > (second?.pixelCount ?: 0L) ->
                BestKeepReason.HIGHEST_QUALITY_AND_OLDEST
            second != null && folderPriorityScore(best.relativePath) > folderPriorityScore(second.relativePath) ->
                BestKeepReason.ORIGINAL_CAMERA_AND_OLDEST
            second != null && best.effectiveTimestampSeconds < second.effectiveTimestampSeconds ->
                BestKeepReason.OLDEST_COPY
            else ->
                BestKeepReason.CLEANEST_FILENAME
        }

        return Triple(sorted, best.id, reason)
    }

    private fun folderPriorityScore(relativePath: String): Int {
        val p = relativePath.lowercase()
        return when {
            p.contains("dcim/camera") || p == "camera" -> 5
            p.contains("dcim") || p.startsWith("music") || p.startsWith("movies") -> 4
            p.startsWith("pictures") && !p.contains("screenshot") -> 3
            p.contains("download") || p.contains("documents") -> 2
            p.contains("whatsapp") || p.contains("telegram") || p.contains("sent") || p.contains("cache") -> 0
            else -> 1
        }
    }

    private fun hasDuplicateSuffix(name: String): Boolean {
        val base = name.substringBeforeLast('.')
        return Regex(""".*(\(\d+\)|[-_ ]copy|[-_]\d+)$""", RegexOption.IGNORE_CASE).matches(base)
    }

    private fun computePartialSha256(uri: Uri): String? {
        return try {
            resolver.openInputStream(uri)?.use { stream ->
                val digest = MessageDigest.getInstance("SHA-256")
                val buffer = ByteArray(65_536)
                val bytesRead = stream.read(buffer)
                if (bytesRead > 0) {
                    digest.update(buffer, 0, bytesRead)
                }
                digest.digest().toHexString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun computeFullSha256(uri: Uri): String? {
        return try {
            resolver.openInputStream(uri)?.use { stream ->
                hashStreamSha256(stream)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun hashStreamSha256(inputStream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(65_536)
        var read = inputStream.read(buffer)
        while (read != -1) {
            digest.update(buffer, 0, read)
            read = inputStream.read(buffer)
        }
        return digest.digest().toHexString()
    }

    private fun ByteArray.toHexString(): String {
        val sb = StringBuilder(size * 2)
        for (b in this) {
            sb.append(String.format("%02x", b))
        }
        return sb.toString()
    }

    private fun mimeToCategory(mime: String, name: String): MediaCategory? {
        val lowerMime = mime.lowercase()
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            lowerMime.startsWith("image/") || ext in setOf("jpg", "jpeg", "png", "webp", "heic", "heif", "gif", "bmp") ->
                MediaCategory.PHOTO
            lowerMime.startsWith("video/") || ext in setOf("mp4", "mkv", "mov", "avi", "webm", "3gp", "m4v") ->
                MediaCategory.VIDEO
            lowerMime.startsWith("audio/") || ext in setOf("mp3", "m4a", "wav", "flac", "ogg", "aac", "opus", "amr") ->
                MediaCategory.AUDIO
            else -> null
        }
    }

    /**
     * Deletes SAF documents directly via DocumentsContract.
     * Returns pair of (deletedIds, failedCount).
     */
    suspend fun deleteSafFiles(files: List<MediaFile>): Pair<Set<String>, Int> = withContext(Dispatchers.IO) {
        val deletedIds = mutableSetOf<String>()
        var failed = 0
        for (file in files) {
            val ok = try {
                DocumentsContract.deleteDocument(resolver, file.uri)
            } catch (_: Exception) {
                false
            }
            if (ok) deletedIds.add(file.id) else failed++
        }
        deletedIds to failed
    }

    /**
     * Deletes MediaStore files directly (for API 24-29).
     * On API 30+, MainActivity uses MediaStore.createDeleteRequest() via IntentSender.
     */
    suspend fun deleteMediaStoreDirectly(files: List<MediaFile>): Pair<Set<String>, Int> = withContext(Dispatchers.IO) {
        val deletedIds = mutableSetOf<String>()
        var failed = 0
        for (file in files) {
            val rows = try {
                resolver.delete(file.uri, null, null)
            } catch (_: Exception) {
                0
            }
            if (rows > 0) deletedIds.add(file.id) else failed++
        }
        deletedIds to failed
    }
}
