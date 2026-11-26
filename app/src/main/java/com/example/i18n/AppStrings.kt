package com.example.i18n

import com.example.model.AppLanguage
import com.example.model.BestKeepReason
import com.example.model.MediaCategory
import com.example.model.ScanPhase
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

data class TwinTraceStrings(
    val appName: String,
    val offlineBadge: String,
    // Bottom Navigation
    val navHome: String,
    val navResults: String,
    val navSettings: String,
    // Home Dashboard
    val twinScoreTitle: String,
    val twinScoreSubtitleSpotless: String,
    val twinScoreSubtitleGood: String,
    val twinScoreSubtitleAttention: String,
    val twinScoreSubtitleReady: String,
    val spaceSavedLabel: String,
    val duplicatesRemovedLabel: String,
    val scansDoneLabel: String,
    val recoverableNowLabel: String,
    val deviceStorageTitle: String,
    val storageUsedOf: (String, String) -> String,
    val storageFree: (String) -> String,
    val scanScopeTitle: String,
    val photosLabel: String,
    val videosLabel: String,
    val audioLabel: String,
    val startDeepScan: String,
    val rescanDevice: String,
    val scanSpecificFolder: String,
    val viewResultsAction: (Int) -> String,
    val partialAccessBannerTitle: String,
    val partialAccessBannerBody: String,
    val grantFullAccess: String,
    val lastScanPrefix: String,
    val neverScanned: String,
    val selectAtLeastOneCategory: String,
    // Live Scan Progress
    val scanningTitle: String,
    val phaseIndexingPhotos: String,
    val phaseIndexingVideos: String,
    val phaseIndexingAudio: String,
    val phaseIndexingFolder: String,
    val phaseGroupingSize: String,
    val phaseHashing: String,
    val filesScannedLabel: String,
    val duplicatesFoundLabel: String,
    val spaceRecoverableLabel: String,
    val verifyingHashProgress: (Int, Int) -> String,
    val cancelScan: String,
    val scanCancelledMessage: String,
    val scanErrorTitle: String,
    val retryScan: String,
    // Permission Rationale Screen
    val permTitle: String,
    val permSubtitle: String,
    val permPoint1Title: String,
    val permPoint1Body: String,
    val permPoint2Title: String,
    val permPoint2Body: String,
    val permPoint3Title: String,
    val permPoint3Body: String,
    val permAllowButton: String,
    val permPickFolderInstead: String,
    val permOpenSettings: String,
    val permDeniedHint: String,
    val permNotNow: String,
    // Results Screen
    val resultsTitle: String,
    val filterAll: String,
    val sortLargestSpace: String,
    val sortMostCopies: String,
    val sortNewest: String,
    val selectAllExceptOne: String,
    val clearSelection: String,
    val groupsFoundSummary: (Int, String) -> String,
    val copiesBadge: (Int) -> String,
    val reclaimableTag: (String) -> String,
    val bestToKeepBadge: String,
    val keepBestAction: String,
    val allCopiesSelectedWarning: String,
    val selectedSummary: (Int, String) -> String,
    val deleteSelectedButton: String,
    val reasonHighestQualityOldest: String,
    val reasonOriginalCameraOldest: String,
    val reasonOldestCopy: String,
    val reasonCleanestName: String,
    // Results Empty States
    val emptyNoScanTitle: String,
    val emptyNoScanBody: String,
    val emptyCleanTitle: String,
    val emptyCleanBody: (Int) -> String,
    val emptyFilterTitle: String,
    val emptyFilterBody: String,
    val adjustMinSizeAction: String,
    // File Preview Dialog
    val previewTitle: String,
    val metaSize: String,
    val metaDate: String,
    val metaPath: String,
    val metaResolution: String,
    val metaDuration: String,
    val metaHash: String,
    val closeAction: String,
    val markKeepAction: String,
    val markDeleteAction: String,
    // Delete Confirmation Dialog
    val deleteConfirmTitle: String,
    val deleteConfirmBody: (Int, String) -> String,
    val deleteAllCopiesDangerNote: (Int) -> String,
    val deleteConfirmButton: String,
    val cancelAction: String,
    val deletingProgress: String,
    val deletedSuccessSnackbar: (Int, String) -> String,
    val deleteCancelledSnackbar: String,
    val deletePartialErrorSnackbar: (Int, Int) -> String,
    // Settings Screen
    val settingsTitle: String,
    val minFileSizeTitle: String,
    val minFileSizeDesc: String,
    val minSizeAny: String,
    val themeTitle: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val languageTitle: String,
    val languageEnglish: String,
    val languageHindi: String,
    val privacyGuaranteeTitle: String,
    val privacyGuaranteeBody: String,
    val noInternetChip: String,
    val noAnalyticsChip: String,
    val sha256LocalChip: String,
    val resetStatsTitle: String,
    val resetStatsDesc: String,
    val resetStatsButton: String,
    val resetStatsConfirmTitle: String,
    val resetStatsConfirmBody: String,
    val resetConfirmAction: String,
    val statsResetSnackbar: String,
    val folderScanHint: String
)

private val EnglishStrings = TwinTraceStrings(
    appName = "Twin Trace",
    offlineBadge = "100% Offline • SHA-256 Verified",
    navHome = "Home",
    navResults = "Results",
    navSettings = "Settings",
    twinScoreTitle = "Twin Score",
    twinScoreSubtitleSpotless = "Spotless! Your media library has zero duplicates.",
    twinScoreSubtitleGood = "Looking clean. A few duplicate copies can be cleared.",
    twinScoreSubtitleAttention = "Duplicates detected — reclaim valuable storage now.",
    twinScoreSubtitleReady = "Run a local SHA-256 scan to measure your library health.",
    spaceSavedLabel = "Space Saved",
    duplicatesRemovedLabel = "Removed",
    scansDoneLabel = "Scans",
    recoverableNowLabel = "Recoverable",
    deviceStorageTitle = "Device Storage",
    storageUsedOf = { used, total -> "$used used of $total" },
    storageFree = { free -> "$free free" },
    scanScopeTitle = "Media Categories",
    photosLabel = "Photos",
    videosLabel = "Videos",
    audioLabel = "Audio",
    startDeepScan = "Start Deep Scan",
    rescanDevice = "Scan Again",
    scanSpecificFolder = "Scan Folder (SAF)",
    viewResultsAction = { count -> "Review $count Duplicates" },
    partialAccessBannerTitle = "Limited Media Access",
    partialAccessBannerBody = "Only selected photos & videos are visible. Grant full access to catch every duplicate.",
    grantFullAccess = "Allow All",
    lastScanPrefix = "Last scan:",
    neverScanned = "Not scanned yet",
    selectAtLeastOneCategory = "Select at least one media category to scan.",
    scanningTitle = "Scanning Locally",
    phaseIndexingPhotos = "Indexing device photos…",
    phaseIndexingVideos = "Indexing device videos…",
    phaseIndexingAudio = "Indexing audio files…",
    phaseIndexingFolder = "Reading selected folder…",
    phaseGroupingSize = "Grouping files by exact byte size…",
    phaseHashing = "Confirming twins with SHA-256…",
    filesScannedLabel = "Files Scanned",
    duplicatesFoundLabel = "Duplicates",
    spaceRecoverableLabel = "Recoverable",
    verifyingHashProgress = { done, total -> "Verifying $done of $total size matches" },
    cancelScan = "Cancel Scan",
    scanCancelledMessage = "Scan cancelled.",
    scanErrorTitle = "Scan Interrupted",
    retryScan = "Try Again",
    permTitle = "Private On-Device Media Access",
    permSubtitle = "Twin Trace needs permission to read your photos, videos, and audio so it can detect exact duplicate copies.",
    permPoint1Title = "Two-Stage SHA-256 Precision",
    permPoint1Body = "Files are first grouped by exact byte size, then verified locally with cryptographic SHA-256 hashing.",
    permPoint2Title = "100% Offline & Zero Tracking",
    permPoint2Body = "No internet permission, no cloud uploads, and zero analytics. Your media never leaves your phone.",
    permPoint3Title = "You Always Confirm Deletion",
    permPoint3Body = "Twin Trace auto-marks the best original to keep and never deletes a single file without your confirmation.",
    permAllowButton = "Grant Media Permission",
    permPickFolderInstead = "Or Pick a Specific Folder",
    permOpenSettings = "Open App Settings",
    permDeniedHint = "Permission was previously denied. Open App Settings to allow Photos, Videos & Audio, or pick a specific folder below.",
    permNotNow = "Not Now",
    resultsTitle = "Duplicate Results",
    filterAll = "All",
    sortLargestSpace = "Most Space",
    sortMostCopies = "Most Copies",
    sortNewest = "Newest",
    selectAllExceptOne = "Select All Except One",
    clearSelection = "Clear Selection",
    groupsFoundSummary = { groups, space -> "$groups groups • $space recoverable" },
    copiesBadge = { count -> "$count copies" },
    reclaimableTag = { space -> "Save $space" },
    bestToKeepBadge = "BEST TO KEEP",
    keepBestAction = "Keep Best",
    allCopiesSelectedWarning = "Warning: All copies in this group are selected!",
    selectedSummary = { count, space -> "$count selected • $space" },
    deleteSelectedButton = "Delete",
    reasonHighestQualityOldest = "Highest quality & oldest",
    reasonOriginalCameraOldest = "Original folder & oldest",
    reasonOldestCopy = "Oldest copy",
    reasonCleanestName = "Original filename",
    emptyNoScanTitle = "No Scan Results Yet",
    emptyNoScanBody = "Start a local scan from the Home tab or pick a folder to uncover hidden duplicate photos, videos, and audio.",
    emptyCleanTitle = "Zero Duplicates Found!",
    emptyCleanBody = { scanned -> "Checked $scanned media files with SHA-256. Every file is unique — your storage is spotless." },
    emptyFilterTitle = "No Matches in This Category",
    emptyFilterBody = "Switch back to All to view duplicate groups in other media categories.",
    adjustMinSizeAction = "Check Min File Size",
    previewTitle = "File Details",
    metaSize = "Size",
    metaDate = "Date",
    metaPath = "Location",
    metaResolution = "Resolution",
    metaDuration = "Duration",
    metaHash = "SHA-256",
    closeAction = "Close",
    markKeepAction = "Keep This File",
    markDeleteAction = "Select for Deletion",
    deleteConfirmTitle = "Delete Duplicate Files?",
    deleteConfirmBody = { count, space -> "You are about to permanently remove $count duplicate files and free up $space of storage." },
    deleteAllCopiesDangerNote = { groups -> "Caution: $groups group(s) have ALL copies selected — no copy will remain unless you uncheck one." },
    deleteConfirmButton = "Delete Files",
    cancelAction = "Cancel",
    deletingProgress = "Removing selected duplicates…",
    deletedSuccessSnackbar = { count, space -> "Removed $count duplicates • Freed $space" },
    deleteCancelledSnackbar = "Deletion cancelled — no files were removed.",
    deletePartialErrorSnackbar = { deleted, failed -> "Removed $deleted files ($failed could not be deleted)." },
    settingsTitle = "Settings",
    minFileSizeTitle = "Minimum File Size",
    minFileSizeDesc = "Skip tiny files or thumbnails smaller than this threshold during scans.",
    minSizeAny = "Any (0 KB)",
    themeTitle = "Appearance",
    themeSystem = "System",
    themeLight = "Light",
    themeDark = "Dark",
    languageTitle = "Language / भाषा",
    languageEnglish = "English",
    languageHindi = "हिन्दी (Hindi)",
    privacyGuaranteeTitle = "Offline Privacy Guarantee",
    privacyGuaranteeBody = "Twin Trace has no INTERNET permission in its Android manifest. All scanning, SHA-256 hashing, and cleanup happen strictly on your device.",
    noInternetChip = "No Internet",
    noAnalyticsChip = "No Analytics",
    sha256LocalChip = "Local SHA-256",
    resetStatsTitle = "Twin Score History",
    resetStatsDesc = "Clear saved totals for space reclaimed and duplicates removed.",
    resetStatsButton = "Reset Stats",
    resetStatsConfirmTitle = "Reset Twin Score Stats?",
    resetStatsConfirmBody = "This resets your cumulative space saved and duplicates removed counters to zero. Your actual files are unaffected.",
    resetConfirmAction = "Reset",
    statsResetSnackbar = "Twin Score history reset.",
    folderScanHint = "Folder scanned via Storage Access Framework"
)

private val HindiStrings = TwinTraceStrings(
    appName = "ट्विन ट्रेस",
    offlineBadge = "100% ऑफ़लाइन • SHA-256 सत्यापित",
    navHome = "होम",
    navResults = "परिणाम",
    navSettings = "सेटिंग्स",
    twinScoreTitle = "ट्विन स्कोर",
    twinScoreSubtitleSpotless = "बेदाग! आपकी मीडिया लाइब्रेरी में कोई डुप्लिकेट नहीं है।",
    twinScoreSubtitleGood = "अच्छा स्कोर। कुछ डुप्लिकेट फ़ाइलें हटाई जा सकती हैं।",
    twinScoreSubtitleAttention = "डुप्लिकेट फ़ाइलें मिलीं — अभी कीमती स्टोरेज खाली करें।",
    twinScoreSubtitleReady = "लाइब्रेरी जांचने के लिए ऑफ़लाइन SHA-256 स्कैन चलाएं।",
    spaceSavedLabel = "बचाई गई जगह",
    duplicatesRemovedLabel = "हटाए गए",
    scansDoneLabel = "स्कैन",
    recoverableNowLabel = "बचत संभव",
    deviceStorageTitle = "डिवाइस स्टोरेज",
    storageUsedOf = { used, total -> "$total में से $used उपयोग" },
    storageFree = { free -> "$free खाली" },
    scanScopeTitle = "मीडिया श्रेणियाँ",
    photosLabel = "फ़ोटो",
    videosLabel = "वीडियो",
    audioLabel = "ऑडियो",
    startDeepScan = "गहरा स्कैन शुरू करें",
    rescanDevice = "फिर से स्कैन करें",
    scanSpecificFolder = "फ़ोल्डर स्कैन (SAF)",
    viewResultsAction = { count -> "$count डुप्लिकेट देखें" },
    partialAccessBannerTitle = "सीमित मीडिया अनुमति",
    partialAccessBannerBody = "केवल चुनी हुई फ़ोटो/वीडियो दिख रही हैं। सभी डुप्लिकेट खोजने के लिए पूर्ण अनुमति दें।",
    grantFullAccess = "सभी की अनुमति दें",
    lastScanPrefix = "अंतिम स्कैन:",
    neverScanned = "अभी तक स्कैन नहीं हुआ",
    selectAtLeastOneCategory = "स्कैन करने के लिए कम से कम एक मीडिया श्रेणी चुनें।",
    scanningTitle = "ऑफ़लाइन स्कैनिंग",
    phaseIndexingPhotos = "फ़ोटो सूचीबद्ध हो रहे हैं…",
    phaseIndexingVideos = "वीडियो सूचीबद्ध हो रहे हैं…",
    phaseIndexingAudio = "ऑडियो फ़ाइलें सूचीबद्ध हो रही हैं…",
    phaseIndexingFolder = "चयनित फ़ोल्डर पढ़ा जा रहा है…",
    phaseGroupingSize = "समान आकार की फ़ाइलें समूहीकृत हो रही हैं…",
    phaseHashing = "SHA-256 हैश से डुप्लिकेट पुष्टि हो रही है…",
    filesScannedLabel = "स्कैन फ़ाइलें",
    duplicatesFoundLabel = "डुप्लिकेट मिले",
    spaceRecoverableLabel = "संभावित बचत",
    verifyingHashProgress = { done, total -> "$total में से $done मिलान सत्यापित" },
    cancelScan = "स्कैन रद्द करें",
    scanCancelledMessage = "स्कैन रद्द किया गया।",
    scanErrorTitle = "स्कैन में त्रुटि",
    retryScan = "पुनः प्रयास करें",
    permTitle = "निजी ऑन-डिवाइस मीडिया अनुमति",
    permSubtitle = "डुप्लिकेट कॉपियाँ पहचानने के लिए ट्विन ट्रेस को आपके फ़ोटो, वीडियो और ऑडियो पढ़ने की अनुमति चाहिए।",
    permPoint1Title = "दो-चरणीय SHA-256 सटीकता",
    permPoint1Body = "फ़ाइलें पहले सटीक बाइट आकार से समूहीकृत होती हैं, फिर स्थानीय SHA-256 हैश से 100% सत्यापित होती हैं।",
    permPoint2Title = "100% ऑफ़लाइन और शून्य ट्रैकिंग",
    permPoint2Body = "कोई इंटरनेट अनुमति नहीं, कोई क्लाउड अपलोड नहीं और कोई एनालिटिक्स नहीं। आपका डेटा फ़ोन में ही रहता है।",
    permPoint3Title = "हटाने से पहले आपकी पुष्टि अनिवार्य",
    permPoint3Body = "ट्विन ट्रेस सर्वोत्तम मूल फ़ाइल को सुरक्षित चिह्नित करता है और आपकी मंजूरी के बिना कुछ नहीं हटाता।",
    permAllowButton = "मीडिया अनुमति दें",
    permPickFolderInstead = "या कोई विशेष फ़ोल्डर चुनें",
    permOpenSettings = "ऐप सेटिंग्स खोलें",
    permDeniedHint = "अनुमति पहले अस्वीकार की गई थी। ऐप सेटिंग्स में मीडिया अनुमति दें या नीचे कोई फ़ोल्डर चुनें।",
    permNotNow = "अभी नहीं",
    resultsTitle = "डुप्लिकेट परिणाम",
    filterAll = "सभी",
    sortLargestSpace = "अधिकतम जगह",
    sortMostCopies = "अधिकतम कॉपियाँ",
    sortNewest = "नवीनतम",
    selectAllExceptOne = "एक को छोड़कर सभी चुनें",
    clearSelection = "चयन साफ़ करें",
    groupsFoundSummary = { groups, space -> "$groups समूह • $space बचत संभव" },
    copiesBadge = { count -> "$count कॉपियाँ" },
    reclaimableTag = { space -> "$space बचाएं" },
    bestToKeepBadge = "रखने योग्य",
    keepBestAction = "सर्वोत्तम रखें",
    allCopiesSelectedWarning = "चेतावनी: इस समूह की सभी कॉपियाँ चुनी गई हैं!",
    selectedSummary = { count, space -> "$count चयनित • $space" },
    deleteSelectedButton = "हटाएं",
    reasonHighestQualityOldest = "उच्चतम गुणवत्ता और सबसे पुराना",
    reasonOriginalCameraOldest = "मूल फ़ोल्डर और सबसे पुराना",
    reasonOldestCopy = "सबसे पुरानी कॉपी",
    reasonCleanestName = "मूल फ़ाइल नाम",
    emptyNoScanTitle = "अभी कोई स्कैन परिणाम नहीं",
    emptyNoScanBody = "छिपे हुए डुप्लिकेट फ़ोटो, वीडियो और ऑडियो खोजने के लिए होम टैब से स्कैन शुरू करें या फ़ोल्डर चुनें।",
    emptyCleanTitle = "कोई डुप्लिकेट नहीं मिला!",
    emptyCleanBody = { scanned -> "SHA-256 से $scanned मीडिया फ़ाइलों की जांच हुई। हर फ़ाइल अद्वितीय है — आपका स्टोरेज साफ़ है।" },
    emptyFilterTitle = "इस श्रेणी में कोई डुप्लिकेट नहीं",
    emptyFilterBody = "अन्य श्रेणियों के परिणाम देखने के लिए 'सभी' फ़िल्टर चुनें।",
    adjustMinSizeAction = "न्यूनतम आकार बदलें",
    previewTitle = "फ़ाइल विवरण",
    metaSize = "आकार",
    metaDate = "दिनांक",
    metaPath = "स्थान",
    metaResolution = "रिज़ॉल्यूशन",
    metaDuration = "अवधि",
    metaHash = "SHA-256",
    closeAction = "बंद करें",
    markKeepAction = "इस फ़ाइल को रखें",
    markDeleteAction = "हटाने के लिए चुनें",
    deleteConfirmTitle = "डुप्लिकेट फ़ाइलें हटाएं?",
    deleteConfirmBody = { count, space -> "आप $count डुप्लिकेट फ़ाइलें स्थायी रूप से हटाने और $space स्टोरेज खाली करने जा रहे हैं।" },
    deleteAllCopiesDangerNote = { groups -> "सावधान: $groups समूह(ों) की सभी कॉपियाँ चुनी गई हैं — एक अनचेक न करने पर कोई कॉपी नहीं बचेगी।" },
    deleteConfirmButton = "फ़ाइलें हटाएं",
    cancelAction = "रद्द करें",
    deletingProgress = "चयनित डुप्लिकेट हटाए जा रहे हैं…",
    deletedSuccessSnackbar = { count, space -> "$count डुप्लिकेट हटाए गए • $space खाली हुआ" },
    deleteCancelledSnackbar = "हटाना रद्द किया गया — कोई फ़ाइल नहीं हटाई गई।",
    deletePartialErrorSnackbar = { deleted, failed -> "$deleted फ़ाइलें हटाई गईं ($failed हटाई नहीं जा सकीं)।" },
    settingsTitle = "सेटिंग्स",
    minFileSizeTitle = "न्यूनतम फ़ाइल आकार",
    minFileSizeDesc = "स्कैन के दौरान इस सीमा से छोटी फ़ाइलों या थंबनेल को छोड़ दें।",
    minSizeAny = "कोई भी (0 KB)",
    themeTitle = "थीम मोड",
    themeSystem = "सिस्टम",
    themeLight = "लाइट",
    themeDark = "डार्क",
    languageTitle = "भाषा / Language",
    languageEnglish = "English",
    languageHindi = "हिन्दी (Hindi)",
    privacyGuaranteeTitle = "ऑफ़लाइन गोपनीयता गारंटी",
    privacyGuaranteeBody = "ट्विन ट्रेस में INTERNET अनुमति नहीं है। सभी स्कैनिंग, SHA-256 हैशिंग और सफ़ाई पूरी तरह आपके डिवाइस पर होती है।",
    noInternetChip = "इंटरनेट नहीं",
    noAnalyticsChip = "ट्रैकिंग नहीं",
    sha256LocalChip = "लोकल SHA-256",
    resetStatsTitle = "ट्विन स्कोर इतिहास",
    resetStatsDesc = "बचाई गई कुल जगह और हटाए गए डुप्लिकेट के आंकड़े रीसेट करें।",
    resetStatsButton = "आंकड़े रीसेट करें",
    resetStatsConfirmTitle = "ट्विन स्कोर आंकड़े रीसेट करें?",
    resetStatsConfirmBody = "यह आपकी कुल बचाई गई जगह और हटाए गए डुप्लिकेट की गिनती शून्य कर देगा। आपकी फ़ाइलों पर कोई असर नहीं पड़ेगा।",
    resetConfirmAction = "रीसेट करें",
    statsResetSnackbar = "ट्विन स्कोर इतिहास रीसेट हो गया।",
    folderScanHint = "स्टोरेज एक्सेस फ़्रेमवर्क द्वारा फ़ोल्डर स्कैन किया गया"
)

fun stringsFor(language: AppLanguage): TwinTraceStrings = when (language) {
    AppLanguage.ENGLISH -> EnglishStrings
    AppLanguage.HINDI -> HindiStrings
}

fun TwinTraceStrings.phaseLabel(phase: ScanPhase): String = when (phase) {
    ScanPhase.INDEXING_PHOTOS -> phaseIndexingPhotos
    ScanPhase.INDEXING_VIDEOS -> phaseIndexingVideos
    ScanPhase.INDEXING_AUDIO -> phaseIndexingAudio
    ScanPhase.INDEXING_FOLDER -> phaseIndexingFolder
    ScanPhase.GROUPING_BY_SIZE -> phaseGroupingSize
    ScanPhase.HASHING_CANDIDATES -> phaseHashing
    else -> scanningTitle
}

fun TwinTraceStrings.categoryLabel(category: MediaCategory): String = when (category) {
    MediaCategory.PHOTO -> photosLabel
    MediaCategory.VIDEO -> videosLabel
    MediaCategory.AUDIO -> audioLabel
}

fun TwinTraceStrings.reasonLabel(reason: BestKeepReason): String = when (reason) {
    BestKeepReason.HIGHEST_QUALITY_AND_OLDEST -> reasonHighestQualityOldest
    BestKeepReason.ORIGINAL_CAMERA_AND_OLDEST -> reasonOriginalCameraOldest
    BestKeepReason.OLDEST_COPY -> reasonOldestCopy
    BestKeepReason.CLEANEST_FILENAME -> reasonCleanestName
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return if (digitGroups <= 1) {
        String.format(Locale.US, "%.0f %s", value, units[digitGroups])
    } else {
        String.format(Locale.US, "%.2f %s", value, units[digitGroups])
    }
}

fun formatDateFromSeconds(timestampSeconds: Long, language: AppLanguage): String {
    if (timestampSeconds <= 0L) return "—"
    val locale = if (language == AppLanguage.HINDI) Locale("hi", "IN") else Locale.getDefault()
    val formatter = DateFormat.getDateInstance(DateFormat.MEDIUM, locale)
    return formatter.format(Date(timestampSeconds * 1000L))
}

fun formatTimestampMs(timestampMs: Long, language: AppLanguage): String {
    if (timestampMs <= 0L) return ""
    val locale = if (language == AppLanguage.HINDI) Locale("hi", "IN") else Locale.getDefault()
    val formatter = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT, locale)
    return formatter.format(Date(timestampMs))
}

fun formatDurationMs(durationMs: Long): String {
    if (durationMs <= 0L) return "0:00"
    val totalSeconds = durationMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
