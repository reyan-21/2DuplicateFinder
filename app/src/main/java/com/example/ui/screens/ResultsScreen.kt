package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Deselect
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.i18n.TwinTraceStrings
import com.example.i18n.formatDateFromSeconds
import com.example.i18n.formatFileSize
import com.example.i18n.reasonLabel
import com.example.model.AppLanguage
import com.example.model.DuplicateGroup
import com.example.model.MediaCategory
import com.example.model.MediaFile
import com.example.model.ResultsFilter
import com.example.model.SortOrder
import com.example.ui.components.CleanStorageIllustration
import com.example.ui.components.FilePreviewDialog
import com.example.ui.components.MediaFileThumbnail
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.viewmodel.TwinTraceUiState

@Composable
fun ResultsScreen(
    uiState: TwinTraceUiState,
    strings: TwinTraceStrings,
    onToggleFileSelection: (String) -> Unit,
    onSelectAllExceptOne: () -> Unit,
    onClearSelection: () -> Unit,
    onKeepBestForGroup: (String) -> Unit,
    onSetFilter: (ResultsFilter) -> Unit,
    onSetSortOrder: (SortOrder) -> Unit,
    onOpenPreview: (MediaFile, DuplicateGroup) -> Unit,
    onDismissPreview: () -> Unit,
    onRequestDelete: () -> Unit,
    onConfirmDelete: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onStartScan: () -> Unit,
    onPickFolderScan: () -> Unit,
    onGoToSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visibleGroups = uiState.filteredSortedGroups
    var showSortMenu by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.resultsTitle,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (uiState.duplicateGroups.isNotEmpty()) {
                        Text(
                            text = strings.groupsFoundSummary(
                                uiState.duplicateGroups.size,
                                formatFileSize(uiState.totalRecoverableBytes)
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else if (uiState.lastScanWasSafFolder) {
                        Text(
                            text = strings.folderScanHint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (uiState.duplicateGroups.isNotEmpty()) {
                    Box {
                        IconButton(
                            onClick = { showSortMenu = true },
                            modifier = Modifier.testTag("results_sort_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Sort,
                                contentDescription = strings.sortLargestSpace,
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        DropdownMenu(
                            expanded = showSortMenu,
                            onDismissRequest = { showSortMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.sortLargestSpace,
                                        fontWeight = if (uiState.sortOrder == SortOrder.LARGEST_SPACE) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSetSortOrder(SortOrder.LARGEST_SPACE)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.sortMostCopies,
                                        fontWeight = if (uiState.sortOrder == SortOrder.MOST_COPIES) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSetSortOrder(SortOrder.MOST_COPIES)
                                    showSortMenu = false
                                }
                            )
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = strings.sortNewest,
                                        fontWeight = if (uiState.sortOrder == SortOrder.NEWEST) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    onSetSortOrder(SortOrder.NEWEST)
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }

            // Empty States vs Results List
            when {
                uiState.duplicateGroups.isEmpty() && !uiState.hasCompletedScanInSession -> {
                    ResultsEmptyNoScan(
                        strings = strings,
                        onStartScan = onStartScan,
                        onPickFolderScan = onPickFolderScan
                    )
                }

                uiState.duplicateGroups.isEmpty() && uiState.hasCompletedScanInSession -> {
                    ResultsEmptyClean(
                        scannedCount = uiState.scanProgress.filesScanned,
                        strings = strings,
                        onRescan = onStartScan,
                        onAdjustMinSize = onGoToSettings
                    )
                }

                else -> {
                    // Category Filter Row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val photoCount = uiState.duplicateGroups.count { it.category == MediaCategory.PHOTO }
                        val videoCount = uiState.duplicateGroups.count { it.category == MediaCategory.VIDEO }
                        val audioCount = uiState.duplicateGroups.count { it.category == MediaCategory.AUDIO }

                        ResultsFilterChip(
                            label = "${strings.filterAll} (${uiState.duplicateGroups.size})",
                            selected = uiState.resultsFilter == ResultsFilter.ALL,
                            onClick = { onSetFilter(ResultsFilter.ALL) },
                            tag = "filter_all"
                        )
                        if (photoCount > 0) {
                            ResultsFilterChip(
                                label = "${strings.photosLabel} ($photoCount)",
                                selected = uiState.resultsFilter == ResultsFilter.PHOTO,
                                onClick = { onSetFilter(ResultsFilter.PHOTO) },
                                tag = "filter_photos"
                            )
                        }
                        if (videoCount > 0) {
                            ResultsFilterChip(
                                label = "${strings.videosLabel} ($videoCount)",
                                selected = uiState.resultsFilter == ResultsFilter.VIDEO,
                                onClick = { onSetFilter(ResultsFilter.VIDEO) },
                                tag = "filter_videos"
                            )
                        }
                        if (audioCount > 0) {
                            ResultsFilterChip(
                                label = "${strings.audioLabel} ($audioCount)",
                                selected = uiState.resultsFilter == ResultsFilter.AUDIO,
                                onClick = { onSetFilter(ResultsFilter.AUDIO) },
                                tag = "filter_audio"
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Smart Selection Toolbar ("Select all except one" / "Clear selection")
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilledTonalButton(
                            onClick = onSelectAllExceptOne,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("select_all_except_one_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CheckBox,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.selectAllExceptOne,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }

                        if (uiState.selectedFileIds.isNotEmpty()) {
                            OutlinedButton(
                                onClick = onClearSelection,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("clear_selection_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Deselect,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = strings.clearSelection,
                                    maxLines = 1,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (visibleGroups.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.emptyFilterTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.emptyFilterBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = 18.dp,
                                end = 18.dp,
                                top = 4.dp,
                                bottom = if (uiState.selectedFileIds.isNotEmpty()) 104.dp else 20.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(
                                items = visibleGroups,
                                key = { it.groupId }
                            ) { group ->
                                DuplicateGroupCard(
                                    group = group,
                                    selectedFileIds = uiState.selectedFileIds,
                                    strings = strings,
                                    language = uiState.settings.language,
                                    onToggleFile = onToggleFileSelection,
                                    onKeepBest = { onKeepBestForGroup(group.groupId) },
                                    onPreviewFile = { file -> onOpenPreview(file, group) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating Delete Action Bar
        AnimatedVisibility(
            visible = uiState.selectedFileIds.isNotEmpty() && uiState.duplicateGroups.isNotEmpty(),
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 720.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.inverseSurface,
                shadowElevation = 8.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.selectedSummary(
                                uiState.selectedFiles.size,
                                formatFileSize(uiState.selectedBytes)
                            ),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.inverseOnSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.groupsWithAllCopiesSelectedCount > 0) {
                            Text(
                                text = strings.allCopiesSelectedWarning,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.errorContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Button(
                        onClick = onRequestDelete,
                        enabled = !uiState.isDeleting,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("delete_selected_button")
                    ) {
                        if (uiState.isDeleting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onError
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.deleteSelectedButton,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    // File Preview Dialog
    val previewFile = uiState.previewFile
    val previewGroup = uiState.previewGroup
    if (previewFile != null && previewGroup != null) {
        FilePreviewDialog(
            file = previewFile,
            group = previewGroup,
            isSelectedForDeletion = previewFile.id in uiState.selectedFileIds,
            strings = strings,
            language = uiState.settings.language,
            onToggleSelect = { onToggleFileSelection(previewFile.id) },
            onDismiss = onDismissPreview
        )
    }

    // Delete Confirmation Dialog
    if (uiState.showDeleteConfirmDialog) {
        val allSelectedGroups = uiState.groupsWithAllCopiesSelectedCount
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            icon = {
                Icon(
                    imageVector = Icons.Filled.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = {
                Text(text = strings.deleteConfirmTitle)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.deleteConfirmBody(
                            uiState.selectedFiles.size,
                            formatFileSize(uiState.selectedBytes)
                        ),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (allSelectedGroups > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.WarningAmber,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.deleteAllCopiesDangerNote(allSelectedGroups),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.testTag("confirm_delete_dialog_button")
                ) {
                    Text(strings.deleteConfirmButton)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismissDeleteDialog,
                    modifier = Modifier.testTag("cancel_delete_dialog_button")
                ) {
                    Text(strings.cancelAction)
                }
            }
        )
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    selectedFileIds: Set<String>,
    strings: TwinTraceStrings,
    language: AppLanguage,
    onToggleFile: (String) -> Unit,
    onKeepBest: () -> Unit,
    onPreviewFile: (MediaFile) -> Unit
) {
    val allSelectedInGroup = group.files.isNotEmpty() && group.files.all { it.id in selectedFileIds }
    val categoryIcon = when (group.category) {
        MediaCategory.PHOTO -> Icons.Filled.Image
        MediaCategory.VIDEO -> Icons.Filled.Videocam
        MediaCategory.AUDIO -> Icons.Filled.AudioFile
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("duplicate_group_${group.shortHash}"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .border(
                    width = 1.dp,
                    color = if (allSelectedInGroup) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    } else {
                        MaterialTheme.colorScheme.outlineVariant
                    },
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            // Group Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = categoryIcon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = strings.copiesBadge(group.files.size),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "• ${formatFileSize(group.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "#${group.shortHash} • ${strings.reclaimableTag(formatFileSize(group.recoverableBytes))}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                TextButton(
                    onClick = onKeepBest,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.keepBestAction,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (allSelectedInGroup) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.errorContainer)
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WarningAmber,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = strings.allCopiesSelectedWarning,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }

            // Duplicate File Items
            group.files.forEachIndexed { index, file ->
                if (index > 0) {
                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                        modifier = Modifier.padding(horizontal = 14.dp)
                    )
                }
                val isBest = file.id == group.bestToKeepId
                val isSelected = file.id in selectedFileIds

                DuplicateFileRow(
                    file = file,
                    isBestToKeep = isBest,
                    bestReasonText = if (isBest) strings.reasonLabel(group.bestKeepReason) else null,
                    isSelected = isSelected,
                    strings = strings,
                    language = language,
                    onToggleSelect = { onToggleFile(file.id) },
                    onOpenPreview = { onPreviewFile(file) }
                )
            }
        }
    }
}

@Composable
private fun DuplicateFileRow(
    file: MediaFile,
    isBestToKeep: Boolean,
    bestReasonText: String?,
    isSelected: Boolean,
    strings: TwinTraceStrings,
    language: AppLanguage,
    onToggleSelect: () -> Unit,
    onOpenPreview: () -> Unit
) {
    val rowBg = when {
        isSelected -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.22f)
        isBestToKeep -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.22f)
        else -> MaterialTheme.colorScheme.surface
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBg)
            .clickable(onClick = onOpenPreview)
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MediaFileThumbnail(
            file = file,
            size = 58.dp,
            cornerRadius = 13.dp
        )

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            if (isBestToKeep) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = strings.bestToKeepBadge,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    if (!bestReasonText.isNullOrBlank()) {
                        Text(
                            text = bestReasonText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Text(
                text = file.displayName,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = "${formatFileSize(file.sizeBytes)} • ${formatDateFromSeconds(file.effectiveTimestampSeconds, language)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = file.relativePath,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Minimum 48dp accessible touch target for Checkbox
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onToggleSelect)
                .testTag("file_checkbox_${file.id}"),
            contentAlignment = Alignment.Center
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggleSelect() },
                colors = CheckboxDefaults.colors(
                    checkedColor = MaterialTheme.colorScheme.error,
                    uncheckedColor = MaterialTheme.colorScheme.outline
                )
            )
        }
    }
}

@Composable
private fun ResultsFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        modifier = Modifier
            .height(40.dp)
            .testTag(tag),
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primary,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
        )
    )
}

@Composable
private fun ResultsEmptyNoScan(
    strings: TwinTraceStrings,
    onStartScan: () -> Unit,
    onPickFolderScan: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.size(92.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Radar,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(46.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = strings.emptyNoScanTitle,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.emptyNoScanBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onStartScan,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("empty_start_scan_button"),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(imageVector = Icons.Filled.Radar, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.startDeepScan)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onPickFolderScan,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(imageVector = Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(strings.scanSpecificFolder)
        }
    }
}

@Composable
private fun ResultsEmptyClean(
    scannedCount: Int,
    strings: TwinTraceStrings,
    onRescan: () -> Unit,
    onAdjustMinSize: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CleanStorageIllustration()
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = strings.emptyCleanTitle,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = strings.emptyCleanBody(scannedCount),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRescan,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(strings.rescanDevice)
        }
        Spacer(modifier = Modifier.height(8.dp))
        TextButton(
            onClick = onAdjustMinSize,
            modifier = Modifier.height(48.dp)
        ) {
            Icon(imageVector = Icons.Filled.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(strings.adjustMinSizeAction)
        }
    }
}
