package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.FileCopy
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.i18n.stringsFor
import com.example.model.AppTab
import com.example.model.ThemeMode
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PermissionRationaleScreen
import com.example.ui.screens.ResultsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.TwinTraceTheme
import com.example.viewmodel.TwinTraceEvent
import com.example.viewmodel.TwinTraceViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TwinTraceRootApp(activity = this)
        }
    }
}

@Composable
private fun TwinTraceRootApp(
    activity: ComponentActivity,
    viewModel: TwinTraceViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasAskedPermissionInSession by remember { mutableStateOf(false) }

    val darkTheme = when (uiState.settings.themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    // Keep system status/nav bar icon contrast synced with user theme
    LaunchedEffect(darkTheme) {
        activity.enableEdgeToEdge(
            statusBarStyle = if (darkTheme) {
                SystemBarStyle.dark(Color.Transparent.toArgb())
            } else {
                SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
            },
            navigationBarStyle = if (darkTheme) {
                SystemBarStyle.dark(Color.Transparent.toArgb())
            } else {
                SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
            }
        )
    }

    fun refreshPermissionSnapshot() {
        val snapshot = evaluateMediaPermissions(
            context = context,
            activity = activity,
            hasAskedBefore = hasAskedPermissionInSession
        )
        viewModel.updatePermissionState(
            hasFullAccess = snapshot.hasFullAccess,
            hasPartialAccess = snapshot.hasPartialAccess,
            hasAskedBefore = hasAskedPermissionInSession,
            isPermanentlyDenied = snapshot.isPermanentlyDenied
        )
    }

    // Refresh permissions & device storage on resume (e.g., returning from App Settings)
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshPermissionSnapshot()
                viewModel.refreshStorageInfo()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Runtime Media Permissions Launcher
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        hasAskedPermissionInSession = true
        refreshPermissionSnapshot()
        val snapshot = evaluateMediaPermissions(context, activity, hasAskedBefore = true)
        if (snapshot.hasFullAccess || snapshot.hasPartialAccess) {
            viewModel.startMediaStoreScan()
        }
    }

    // Storage Access Framework (SAF) Folder Picker Launcher
    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(uri, flags)
            } catch (_: SecurityException) {
                // Persistable permission optional; current grant still valid for scan
            }
            viewModel.startSafFolderScan(uri)
        }
    }

    // Android 11+ System Delete Confirmation Launcher
    val deleteIntentSenderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onSystemDeleteResult(result.resultCode == Activity.RESULT_OK)
    }

    // Collect one-shot ViewModel events (Snackbars & System Delete IntentSender)
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is TwinTraceEvent.ShowSnackbar -> {
                    snackbarHostState.showSnackbar(event.message)
                }

                is TwinTraceEvent.LaunchDeleteIntentSender -> {
                    try {
                        deleteIntentSenderLauncher.launch(event.request)
                    } catch (_: Exception) {
                        viewModel.onSystemDeleteResult(false)
                    }
                }
            }
        }
    }

    val strings = remember(uiState.settings.language) {
        stringsFor(uiState.settings.language)
    }

    TwinTraceTheme(darkTheme = darkTheme) {
        if (uiState.showPermissionRationale) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = MaterialTheme.colorScheme.background
            ) { innerPadding ->
                PermissionRationaleScreen(
                    permissionState = uiState.permissionState,
                    strings = strings,
                    onRequestPermissions = {
                        permissionLauncher.launch(requiredMediaPermissions())
                    },
                    onOpenAppSettings = {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        )
                        context.startActivity(intent)
                    },
                    onPickFolderSaf = {
                        folderPickerLauncher.launch(null)
                    },
                    onDismiss = { viewModel.dismissPermissionRationale() },
                    modifier = Modifier.padding(innerPadding)
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp
                val duplicateBadgeCount = uiState.totalDuplicateCopies

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                tonalElevation = 3.dp
                            ) {
                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.HOME,
                                    onClick = { viewModel.selectTab(AppTab.HOME) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.HOME) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                            contentDescription = strings.navHome
                                        )
                                    },
                                    label = { Text(strings.navHome) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_home")
                                )
                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.RESULTS,
                                    onClick = { viewModel.selectTab(AppTab.RESULTS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (duplicateBadgeCount > 0) {
                                                    Badge(
                                                        containerColor = MaterialTheme.colorScheme.secondary,
                                                        contentColor = MaterialTheme.colorScheme.onSecondary
                                                    ) {
                                                        Text(
                                                            text = if (duplicateBadgeCount > 99) "99+" else "$duplicateBadgeCount"
                                                        )
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.activeTab == AppTab.RESULTS) Icons.Filled.FileCopy else Icons.Outlined.FileCopy,
                                                contentDescription = strings.navResults
                                            )
                                        }
                                    },
                                    label = { Text(strings.navResults) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_results")
                                )
                                NavigationBarItem(
                                    selected = uiState.activeTab == AppTab.SETTINGS,
                                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                            contentDescription = strings.navSettings
                                        )
                                    },
                                    label = { Text(strings.navSettings) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier.testTag("nav_settings")
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxHeight()
                            ) {
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.HOME,
                                    onClick = { viewModel.selectTab(AppTab.HOME) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.HOME) Icons.Filled.Dashboard else Icons.Outlined.Dashboard,
                                            contentDescription = strings.navHome
                                        )
                                    },
                                    label = { Text(strings.navHome) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.RESULTS,
                                    onClick = { viewModel.selectTab(AppTab.RESULTS) },
                                    icon = {
                                        BadgedBox(
                                            badge = {
                                                if (duplicateBadgeCount > 0) {
                                                    Badge { Text(if (duplicateBadgeCount > 99) "99+" else "$duplicateBadgeCount") }
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (uiState.activeTab == AppTab.RESULTS) Icons.Filled.FileCopy else Icons.Outlined.FileCopy,
                                                contentDescription = strings.navResults
                                            )
                                        }
                                    },
                                    label = { Text(strings.navResults) }
                                )
                                NavigationRailItem(
                                    selected = uiState.activeTab == AppTab.SETTINGS,
                                    onClick = { viewModel.selectTab(AppTab.SETTINGS) },
                                    icon = {
                                        Icon(
                                            imageVector = if (uiState.activeTab == AppTab.SETTINGS) Icons.Filled.Settings else Icons.Outlined.Settings,
                                            contentDescription = strings.navSettings
                                        )
                                    },
                                    label = { Text(strings.navSettings) }
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (uiState.activeTab) {
                                AppTab.HOME -> {
                                    HomeScreen(
                                        uiState = uiState,
                                        strings = strings,
                                        onStartScan = { viewModel.onStartDeepScanRequested() },
                                        onPickFolderScan = { folderPickerLauncher.launch(null) },
                                        onCancelScan = { viewModel.cancelScan() },
                                        onOpenResults = { viewModel.selectTab(AppTab.RESULTS) },
                                        onRequestFullPermission = {
                                            permissionLauncher.launch(requiredMediaPermissions())
                                        },
                                        onToggleCategory = { category -> viewModel.toggleCategory(category) }
                                    )
                                }

                                AppTab.RESULTS -> {
                                    ResultsScreen(
                                        uiState = uiState,
                                        strings = strings,
                                        onToggleFileSelection = { viewModel.toggleFileSelection(it) },
                                        onSelectAllExceptOne = { viewModel.selectAllExceptOne() },
                                        onClearSelection = { viewModel.clearSelection() },
                                        onKeepBestForGroup = { viewModel.keepBestForGroup(it) },
                                        onSetFilter = { viewModel.setResultsFilter(it) },
                                        onSetSortOrder = { viewModel.setSortOrder(it) },
                                        onOpenPreview = { file, group -> viewModel.openFilePreview(file, group) },
                                        onDismissPreview = { viewModel.dismissFilePreview() },
                                        onRequestDelete = { viewModel.requestDeleteConfirmation() },
                                        onConfirmDelete = { viewModel.confirmDeleteSelected() },
                                        onDismissDeleteDialog = { viewModel.dismissDeleteConfirmation() },
                                        onStartScan = { viewModel.onStartDeepScanRequested() },
                                        onPickFolderScan = { folderPickerLauncher.launch(null) },
                                        onGoToSettings = { viewModel.selectTab(AppTab.SETTINGS) }
                                    )
                                }

                                AppTab.SETTINGS -> {
                                    SettingsScreen(
                                        settings = uiState.settings,
                                        strings = strings,
                                        onSetMinFileSize = { viewModel.setMinFileSizeBytes(it) },
                                        onSetThemeMode = { viewModel.setThemeMode(it) },
                                        onSetLanguage = { viewModel.setLanguage(it) },
                                        onResetStats = { viewModel.resetStats() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class MediaPermissionSnapshot(
    val hasFullAccess: Boolean,
    val hasPartialAccess: Boolean,
    val isPermanentlyDenied: Boolean
)

private fun requiredMediaPermissions(): Array<String> {
    return when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO,
            Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
        )

        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
            Manifest.permission.READ_MEDIA_IMAGES,
            Manifest.permission.READ_MEDIA_VIDEO,
            Manifest.permission.READ_MEDIA_AUDIO
        )

        Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q -> arrayOf(
            Manifest.permission.READ_EXTERNAL_STORAGE,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        )

        else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
}

private fun evaluateMediaPermissions(
    context: Context,
    activity: Activity,
    hasAskedBefore: Boolean
): MediaPermissionSnapshot {
    fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val img = granted(Manifest.permission.READ_MEDIA_IMAGES)
        val vid = granted(Manifest.permission.READ_MEDIA_VIDEO)
        val aud = granted(Manifest.permission.READ_MEDIA_AUDIO)
        val partial = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)

        val hasFull = img && vid && aud
        val hasAny = img || vid || aud || partial
        val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.READ_MEDIA_IMAGES
        ) || ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.READ_MEDIA_AUDIO
        )
        return MediaPermissionSnapshot(
            hasFullAccess = hasFull,
            hasPartialAccess = !hasFull && hasAny,
            isPermanentlyDenied = !hasAny && hasAskedBefore && !showRationale
        )
    } else {
        val read = granted(Manifest.permission.READ_EXTERNAL_STORAGE)
        val showRationale = ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.READ_EXTERNAL_STORAGE
        )
        return MediaPermissionSnapshot(
            hasFullAccess = read,
            hasPartialAccess = false,
            isPermanentlyDenied = !read && hasAskedBefore && !showRationale
        )
    }
}
