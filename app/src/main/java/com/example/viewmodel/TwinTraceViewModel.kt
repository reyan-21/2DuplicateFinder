package com.example.viewmodel

import android.app.Application
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SettingsRepository
import com.example.i18n.formatFileSize
import com.example.i18n.stringsFor
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.AppTab
import com.example.model.DeviceStorageInfo
import com.example.model.DuplicateGroup
import com.example.model.MediaCategory
import com.example.model.MediaFile
import com.example.model.PermissionState
import com.example.model.ResultsFilter
import com.example.model.ScanPhase
import com.example.model.ScanProgress
import com.example.model.SortOrder
import com.example.model.ThemeMode
import com.example.model.TwinStats
import com.example.scanner.DuplicateScanner
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TwinTraceUiState(
    val activeTab: AppTab = AppTab.HOME,
    val showPermissionRationale: Boolean = false,
    val permissionState: PermissionState = PermissionState(),
    val settings: AppSettings = AppSettings(),
    val stats: TwinStats = TwinStats(),
    val storageInfo: DeviceStorageInfo = DeviceStorageInfo(),
    val scanProgress: ScanProgress = ScanProgress(),
    val duplicateGroups: List<DuplicateGroup> = emptyList(),
    val selectedFileIds: Set<String> = emptySet(),
    val resultsFilter: ResultsFilter = ResultsFilter.ALL,
    val sortOrder: SortOrder = SortOrder.LARGEST_SPACE,
    val hasCompletedScanInSession: Boolean = false,
    val lastScanWasSafFolder: Boolean = false,
    val isDeleting: Boolean = false,
    val showDeleteConfirmDialog: Boolean = false,
    val previewFile: MediaFile? = null,
    val previewGroup: DuplicateGroup? = null
) {
    val filteredSortedGroups: List<DuplicateGroup>
        get() {
            val filtered = when (resultsFilter) {
                ResultsFilter.ALL -> duplicateGroups
                ResultsFilter.PHOTO -> duplicateGroups.filter { it.category == MediaCategory.PHOTO }
                ResultsFilter.VIDEO -> duplicateGroups.filter { it.category == MediaCategory.VIDEO }
                ResultsFilter.AUDIO -> duplicateGroups.filter { it.category == MediaCategory.AUDIO }
            }
            return when (sortOrder) {
                SortOrder.LARGEST_SPACE -> filtered.sortedByDescending { it.recoverableBytes }
                SortOrder.MOST_COPIES -> filtered.sortedByDescending { it.files.size }
                SortOrder.NEWEST -> filtered.sortedByDescending { it.latestTimestampSeconds }
            }
        }

    val totalRecoverableBytes: Long
        get() = duplicateGroups.sumOf { it.recoverableBytes }

    val totalDuplicateCopies: Int
        get() = duplicateGroups.sumOf { it.duplicateCount }

    val selectedFiles: List<MediaFile>
        get() = duplicateGroups.flatMap { it.files }.filter { it.id in selectedFileIds }

    val selectedBytes: Long
        get() = selectedFiles.sumOf { it.sizeBytes }

    val groupsWithAllCopiesSelectedCount: Int
        get() = duplicateGroups.count { group ->
            group.files.isNotEmpty() && group.files.all { it.id in selectedFileIds }
        }

    /**
     * Twin Score (0–100):
     * - Reflects library hygiene from latest scan and cleanup progress.
     * - 100 when scanned and zero duplicates remain.
     * - Decreases proportionally with duplicate ratio & recoverable bloat.
     * - Starts cleanly at a baseline of 85 (or 100 if user has already cleaned duplicates) before first scan.
     */
    val twinScore: Int
        get() {
            val remainingDuplicates = if (hasCompletedScanInSession) {
                totalDuplicateCopies
            } else {
                stats.lastDuplicateFilesRemaining
            }
            val scannedBase = if (hasCompletedScanInSession) {
                scanProgress.filesScanned
            } else {
                stats.lastScannedFilesCount
            }

            if (stats.totalScansCompleted == 0 && !hasCompletedScanInSession) {
                return if (stats.totalDuplicatesRemoved > 0) 94 else 82
            }
            if (remainingDuplicates <= 0) return 100

            val ratioPenalty = if (scannedBase > 0) {
                ((remainingDuplicates.toFloat() / scannedBase.toFloat()) * 140f).toInt()
            } else {
                remainingDuplicates * 4
            }
            val countPenalty = (remainingDuplicates * 2).coerceAtMost(35)
            return (100 - maxOf(ratioPenalty, countPenalty)).coerceIn(18, 99)
        }
}

sealed interface TwinTraceEvent {
    data class ShowSnackbar(val message: String) : TwinTraceEvent
    data class LaunchDeleteIntentSender(
        val request: IntentSenderRequest,
        val pendingFileIds: Set<String>,
        val pendingBytes: Long
    ) : TwinTraceEvent
}

class TwinTraceViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SettingsRepository(application)
    private val scanner = DuplicateScanner(application)

    private val _uiState = MutableStateFlow(
        TwinTraceUiState(storageInfo = scanner.getDeviceStorageInfo())
    )
    val uiState: StateFlow<TwinTraceUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<TwinTraceEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<TwinTraceEvent> = _events.asSharedFlow()

    private var activeScanJob: Job? = null
    private var pendingSystemDeleteIds: Set<String> = emptySet()
    private var pendingSystemDeleteBytes: Long = 0L

    init {
        viewModelScope.launch {
            repository.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
            }
        }
        viewModelScope.launch {
            repository.statsFlow.collect { stats ->
                _uiState.update { it.copy(stats = stats) }
            }
        }
    }

    fun refreshStorageInfo() {
        _uiState.update { it.copy(storageInfo = scanner.getDeviceStorageInfo()) }
    }

    fun selectTab(tab: AppTab) {
        _uiState.update { it.copy(activeTab = tab, showPermissionRationale = false) }
    }

    fun updatePermissionState(
        hasFullAccess: Boolean,
        hasPartialAccess: Boolean,
        hasAskedBefore: Boolean,
        isPermanentlyDenied: Boolean
    ) {
        _uiState.update {
            it.copy(
                permissionState = PermissionState(
                    hasFullMediaAccess = hasFullAccess,
                    hasPartialMediaAccess = hasPartialAccess,
                    hasAskedBefore = hasAskedBefore,
                    isPermanentlyDenied = isPermanentlyDenied
                )
            )
        }
    }

    fun openPermissionRationale() {
        _uiState.update { it.copy(showPermissionRationale = true) }
    }

    fun dismissPermissionRationale() {
        _uiState.update { it.copy(showPermissionRationale = false) }
    }

    fun onStartDeepScanRequested() {
        val state = _uiState.value
        val s = stringsFor(state.settings.language)
        if (!state.settings.scanPhotos && !state.settings.scanVideos && !state.settings.scanAudio) {
            emitSnackbar(s.selectAtLeastOneCategory)
            return
        }
        if (!state.permissionState.canScanMediaStore) {
            _uiState.update { it.copy(showPermissionRationale = true) }
            return
        }
        startMediaStoreScan()
    }

    fun startMediaStoreScan() {
        val settings = _uiState.value.settings
        val s = stringsFor(settings.language)
        if (!settings.scanPhotos && !settings.scanVideos && !settings.scanAudio) {
            emitSnackbar(s.selectAtLeastOneCategory)
            return
        }

        activeScanJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = AppTab.HOME,
                showPermissionRationale = false,
                lastScanWasSafFolder = false,
                scanProgress = ScanProgress(phase = ScanPhase.INDEXING_PHOTOS)
            )
        }

        activeScanJob = viewModelScope.launch {
            try {
                val groups = scanner.scanMediaStore(settings) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                applyScanResults(groups = groups, wasSafFolder = false)
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(scanProgress = it.scanProgress.copy(phase = ScanPhase.CANCELLED))
                }
                emitSnackbar(stringsFor(_uiState.value.settings.language).scanCancelledMessage)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        scanProgress = it.scanProgress.copy(
                            phase = ScanPhase.ERROR,
                            errorMessage = e.localizedMessage ?: "Unexpected scan error"
                        )
                    )
                }
            }
        }
    }

    fun startSafFolderScan(treeUri: Uri) {
        val settings = _uiState.value.settings
        val s = stringsFor(settings.language)
        if (!settings.scanPhotos && !settings.scanVideos && !settings.scanAudio) {
            emitSnackbar(s.selectAtLeastOneCategory)
            return
        }

        activeScanJob?.cancel()
        _uiState.update {
            it.copy(
                activeTab = AppTab.HOME,
                showPermissionRationale = false,
                lastScanWasSafFolder = true,
                scanProgress = ScanProgress(phase = ScanPhase.INDEXING_FOLDER)
            )
        }

        activeScanJob = viewModelScope.launch {
            try {
                val groups = scanner.scanSafFolder(treeUri, settings) { progress ->
                    _uiState.update { it.copy(scanProgress = progress) }
                }
                applyScanResults(groups = groups, wasSafFolder = true)
            } catch (_: CancellationException) {
                _uiState.update {
                    it.copy(scanProgress = it.scanProgress.copy(phase = ScanPhase.CANCELLED))
                }
                emitSnackbar(stringsFor(_uiState.value.settings.language).scanCancelledMessage)
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        scanProgress = it.scanProgress.copy(
                            phase = ScanPhase.ERROR,
                            errorMessage = e.localizedMessage ?: "Folder scan failed"
                        )
                    )
                }
            }
        }
    }

    private suspend fun applyScanResults(groups: List<DuplicateGroup>, wasSafFolder: Boolean) {
        // Feature 5: Auto-mark Best-to-Keep and pre-select all other copies!
        val preSelected = computeSelectAllExceptBest(groups)
        val scannedCount = _uiState.value.scanProgress.filesScanned
        val totalDuplicateCopies = groups.sumOf { it.duplicateCount }

        repository.recordScanCompleted(
            filesScanned = scannedCount,
            duplicatesRemaining = totalDuplicateCopies
        )

        _uiState.update {
            it.copy(
                duplicateGroups = groups,
                selectedFileIds = preSelected,
                hasCompletedScanInSession = true,
                lastScanWasSafFolder = wasSafFolder,
                resultsFilter = ResultsFilter.ALL,
                storageInfo = scanner.getDeviceStorageInfo(),
                activeTab = if (groups.isNotEmpty()) AppTab.RESULTS else AppTab.HOME
            )
        }
    }

    fun cancelScan() {
        activeScanJob?.cancel()
        activeScanJob = null
    }

    // Selection actions
    fun toggleFileSelection(fileId: String) {
        _uiState.update { state ->
            val updated = state.selectedFileIds.toMutableSet()
            if (fileId in updated) updated.remove(fileId) else updated.add(fileId)
            state.copy(selectedFileIds = updated)
        }
    }

    fun selectAllExceptOne() {
        _uiState.update { state ->
            val targetGroups = state.filteredSortedGroups
            val updated = state.selectedFileIds.toMutableSet()
            for (group in targetGroups) {
                for (file in group.files) {
                    if (file.id == group.bestToKeepId) {
                        updated.remove(file.id)
                    } else {
                        updated.add(file.id)
                    }
                }
            }
            state.copy(selectedFileIds = updated)
        }
    }

    fun keepBestForGroup(groupId: String) {
        _uiState.update { state ->
            val group = state.duplicateGroups.find { it.groupId == groupId } ?: return@update state
            val updated = state.selectedFileIds.toMutableSet()
            for (file in group.files) {
                if (file.id == group.bestToKeepId) updated.remove(file.id) else updated.add(file.id)
            }
            state.copy(selectedFileIds = updated)
        }
    }

    fun clearSelection() {
        _uiState.update { it.copy(selectedFileIds = emptySet()) }
    }

    fun setResultsFilter(filter: ResultsFilter) {
        _uiState.update { it.copy(resultsFilter = filter) }
    }

    fun setSortOrder(order: SortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
    }

    fun openFilePreview(file: MediaFile, group: DuplicateGroup) {
        _uiState.update { it.copy(previewFile = file, previewGroup = group) }
    }

    fun dismissFilePreview() {
        _uiState.update { it.copy(previewFile = null, previewGroup = null) }
    }

    fun requestDeleteConfirmation() {
        if (_uiState.value.selectedFileIds.isEmpty()) return
        _uiState.update { it.copy(showDeleteConfirmDialog = true) }
    }

    fun dismissDeleteConfirmation() {
        _uiState.update { it.copy(showDeleteConfirmDialog = false) }
    }

    fun confirmDeleteSelected() {
        val state = _uiState.value
        val toDelete = state.selectedFiles
        if (toDelete.isEmpty()) {
            _uiState.update { it.copy(showDeleteConfirmDialog = false) }
            return
        }

        _uiState.update { it.copy(showDeleteConfirmDialog = false, isDeleting = true) }

        val safFiles = toDelete.filter { it.isSafDocument }
        val mediaStoreFiles = toDelete.filter { !it.isSafDocument }

        viewModelScope.launch {
            var deletedIds = emptySet<String>()
            var failedCount = 0

            // 1. Delete SAF documents directly if any
            if (safFiles.isNotEmpty()) {
                val (safDeleted, safFailed) = scanner.deleteSafFiles(safFiles)
                deletedIds = deletedIds + safDeleted
                failedCount += safFailed
            }

            // 2. Delete MediaStore files
            if (mediaStoreFiles.isNotEmpty()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    // Android 11+ requires system-confirmed createDeleteRequest
                    try {
                        val pendingIntent = MediaStore.createDeleteRequest(
                            getApplication<Application>().contentResolver,
                            mediaStoreFiles.map { it.uri }
                        )
                        // Commit any SAF deletions first
                        if (deletedIds.isNotEmpty()) {
                            applyDeletionOutcome(deletedIds, failedCount = 0, showMessage = false)
                        }
                        pendingSystemDeleteIds = mediaStoreFiles.map { it.id }.toSet()
                        pendingSystemDeleteBytes = mediaStoreFiles.sumOf { it.sizeBytes }
                        _events.emit(
                            TwinTraceEvent.LaunchDeleteIntentSender(
                                request = IntentSenderRequest.Builder(pendingIntent.intentSender).build(),
                                pendingFileIds = pendingSystemDeleteIds,
                                pendingBytes = pendingSystemDeleteBytes
                            )
                        )
                        return@launch
                    } catch (_: Exception) {
                        failedCount += mediaStoreFiles.size
                    }
                } else {
                    val (msDeleted, msFailed) = scanner.deleteMediaStoreDirectly(mediaStoreFiles)
                    deletedIds = deletedIds + msDeleted
                    failedCount += msFailed
                }
            }

            applyDeletionOutcome(deletedIds, failedCount, showMessage = true)
        }
    }

    fun onSystemDeleteResult(approved: Boolean) {
        viewModelScope.launch {
            val s = stringsFor(_uiState.value.settings.language)
            if (approved && pendingSystemDeleteIds.isNotEmpty()) {
                applyDeletionOutcome(
                    deletedIds = pendingSystemDeleteIds,
                    failedCount = 0,
                    showMessage = true
                )
            } else {
                _uiState.update { it.copy(isDeleting = false) }
                emitSnackbar(s.deleteCancelledSnackbar)
            }
            pendingSystemDeleteIds = emptySet()
            pendingSystemDeleteBytes = 0L
        }
    }

    private suspend fun applyDeletionOutcome(
        deletedIds: Set<String>,
        failedCount: Int,
        showMessage: Boolean
    ) {
        val state = _uiState.value
        val s = stringsFor(state.settings.language)

        val deletedBytes = state.duplicateGroups
            .flatMap { it.files }
            .filter { it.id in deletedIds }
            .sumOf { it.sizeBytes }

        // Remove deleted files and prune any group left with <= 1 file
        val remainingGroups = state.duplicateGroups.mapNotNull { group ->
            val keptFiles = group.files.filterNot { it.id in deletedIds }
            if (keptFiles.size <= 1) {
                null
            } else {
                val newBestId = if (keptFiles.any { it.id == group.bestToKeepId }) {
                    group.bestToKeepId
                } else {
                    keptFiles.first().id
                }
                group.copy(files = keptFiles, bestToKeepId = newBestId)
            }
        }

        val remainingIds = remainingGroups.flatMap { it.files }.map { it.id }.toSet()
        val updatedSelection = state.selectedFileIds.intersect(remainingIds)
        val remainingDuplicates = remainingGroups.sumOf { it.duplicateCount }

        if (deletedIds.isNotEmpty()) {
            repository.recordDeletion(
                filesDeleted = deletedIds.size,
                bytesFreed = deletedBytes,
                duplicatesRemaining = remainingDuplicates
            )
        }

        _uiState.update {
            it.copy(
                duplicateGroups = remainingGroups,
                selectedFileIds = updatedSelection,
                isDeleting = false,
                storageInfo = scanner.getDeviceStorageInfo()
            )
        }

        if (showMessage) {
            when {
                deletedIds.isNotEmpty() && failedCount == 0 ->
                    emitSnackbar(s.deletedSuccessSnackbar(deletedIds.size, formatFileSize(deletedBytes)))
                deletedIds.isNotEmpty() && failedCount > 0 ->
                    emitSnackbar(s.deletePartialErrorSnackbar(deletedIds.size, failedCount))
                failedCount > 0 ->
                    emitSnackbar(s.deletePartialErrorSnackbar(0, failedCount))
            }
        }
    }

    // Settings mutations
    fun setMinFileSizeBytes(bytes: Long) {
        viewModelScope.launch { repository.setMinFileSizeBytes(bytes) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { repository.setLanguage(language) }
    }

    fun toggleCategory(category: MediaCategory) {
        val current = _uiState.value.settings
        val photos = if (category == MediaCategory.PHOTO) !current.scanPhotos else current.scanPhotos
        val videos = if (category == MediaCategory.VIDEO) !current.scanVideos else current.scanVideos
        val audio = if (category == MediaCategory.AUDIO) !current.scanAudio else current.scanAudio
        viewModelScope.launch { repository.setScanCategories(photos, videos, audio) }
    }

    fun resetStats() {
        viewModelScope.launch {
            repository.resetStats()
            emitSnackbar(stringsFor(_uiState.value.settings.language).statsResetSnackbar)
        }
    }

    private fun computeSelectAllExceptBest(groups: List<DuplicateGroup>): Set<String> {
        val selected = mutableSetOf<String>()
        for (group in groups) {
            for (file in group.files) {
                if (file.id != group.bestToKeepId) {
                    selected.add(file.id)
                }
            }
        }
        return selected
    }

    private fun emitSnackbar(message: String) {
        _events.tryEmit(TwinTraceEvent.ShowSnackbar(message))
    }
}
