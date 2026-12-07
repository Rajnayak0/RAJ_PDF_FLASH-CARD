package com.raj.pdfflashcards.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.ui.screens.ActiveStudySessionScreen
import com.raj.pdfflashcards.ui.screens.AnalyticsScreen
import com.raj.pdfflashcards.ui.screens.DailyPlanScreen
import com.raj.pdfflashcards.ui.screens.DashboardScreen
import com.raj.pdfflashcards.ui.screens.DeckDetailScreen
import com.raj.pdfflashcards.ui.screens.ImportFlowScreen
import com.raj.pdfflashcards.ui.screens.LibraryScreen
import com.raj.pdfflashcards.ui.screens.OnboardingScreen
import com.raj.pdfflashcards.ui.screens.OriginalPdfViewerModal
import com.raj.pdfflashcards.ui.screens.SearchEverythingScreen
import com.raj.pdfflashcards.ui.screens.SettingsScreen
import com.raj.pdfflashcards.ui.screens.StudyHubScreen
import com.raj.pdfflashcards.ui.theme.RajPdfFlashcardsTheme

enum class MainTab(val label: String, val icon: ImageVector) {
    DASHBOARD("Dashboard", Icons.Rounded.Dashboard),
    STUDY("Study", Icons.Rounded.School),
    LIBRARY("Library", Icons.Rounded.FolderCopy),
    ANALYTICS("Analytics", Icons.Rounded.Analytics),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

sealed interface OverlayRoute {
    data object None : OverlayRoute
    data object ImportFlow : OverlayRoute
    data class DeckDetail(val deckId: Long) : OverlayRoute
    data object DailyPlan : OverlayRoute
    data object SearchEverything : OverlayRoute
    data class OriginalPdf(val docId: Long, val page: Int) : OverlayRoute
}

@Composable
fun RajPdfAppRoot(
    viewModel: MainViewModel,
    pendingSharedPdfUris: List<Uri>,
    pendingSharedImageUris: List<Uri>,
    openDueStudyTrigger: Int,
    onConsumeSharedUris: () -> Unit
) {
    val prefs by viewModel.preferences.collectAsState()
    val dashboardState by viewModel.dashboardState.collectAsState()
    val deckSummaries by viewModel.deckSummaries.collectAsState()
    val allDecks by viewModel.allDecks.collectAsState()
    val allDocs by viewModel.allDocuments.collectAsState()
    val allCards by viewModel.allFlashcards.collectAsState()
    val allCardsWithTags by viewModel.allFlashcardsWithTags.collectAsState()
    val allTags by viewModel.allTags.collectAsState()
    val allAchievements by viewModel.allAchievements.collectAsState()
    val analyticsState by viewModel.analyticsState.collectAsState()
    val studyState by viewModel.studyState.collectAsState()
    val importState by viewModel.importState.collectAsState()
    val focusTimer by viewModel.focusTimer.collectAsState()
    val storageStats by viewModel.storageStats.collectAsState()
    val statusBanner by viewModel.statusBanner.collectAsState()

    var currentTab by remember { mutableStateOf(MainTab.DASHBOARD) }
    var overlay by remember { mutableStateOf<OverlayRoute>(OverlayRoute.None) }
    var csvExportDeckId by remember { mutableStateOf<Long?>(null) }
    var pendingAppendDeckId by remember { mutableStateOf<Long?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(statusBanner) {
        statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Handle external Share Intents
    LaunchedEffect(pendingSharedPdfUris, pendingSharedImageUris) {
        if (pendingSharedPdfUris.isNotEmpty()) {
            viewModel.preparePdfImport(pendingSharedPdfUris)
            overlay = OverlayRoute.ImportFlow
            onConsumeSharedUris()
        } else if (pendingSharedImageUris.isNotEmpty()) {
            viewModel.prepareImageImport(pendingSharedImageUris)
            overlay = OverlayRoute.ImportFlow
            onConsumeSharedUris()
        }
    }

    // Handle Notification "STUDY NOW" action
    LaunchedEffect(openDueStudyTrigger) {
        if (openDueStudyTrigger > 0) {
            currentTab = MainTab.STUDY
            overlay = OverlayRoute.None
            viewModel.startStudySession(StudyMode.NORMAL)
        }
    }

    // SAF Pickers
    val pickPdfsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val target = pendingAppendDeckId
        pendingAppendDeckId = null
        if (uris.isNotEmpty()) {
            viewModel.preparePdfImport(uris, targetDeckId = target)
            overlay = OverlayRoute.ImportFlow
        }
    }

    val pickImagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val target = pendingAppendDeckId
        pendingAppendDeckId = null
        if (uris.isNotEmpty()) {
            viewModel.prepareImageImport(uris, targetDeckId = target)
            overlay = OverlayRoute.ImportFlow
        }
    }

    val backupZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { uri -> uri?.let { viewModel.exportBackupZip(it) } }

    val restoreZipLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { viewModel.restoreBackupZip(it) } }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let { viewModel.exportCsv(it, csvExportDeckId) } }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> uri?.let { viewModel.exportHistoryJson(it) } }

    RajPdfFlashcardsTheme(
        themeMode = prefs.themeMode,
        colorPreset = prefs.colorTheme,
        fontScale = prefs.fontScale
    ) {
        if (!prefs.onboardingCompleted) {
            OnboardingScreen(onFinish = { viewModel.completeOnboarding() })
            return@RajPdfFlashcardsTheme
        }

        // Active Study Session or Session Summary takes full screen cleanly
        if (studyState.isActive || studyState.completedSummary != null) {
            BackHandler {
                if (studyState.completedSummary != null) viewModel.dismissStudySummary()
                else viewModel.exitStudySessionEarly()
            }
            ActiveStudySessionScreen(
                state = studyState,
                preferences = prefs,
                documentsById = remember(allDocs) { allDocs.associateBy { it.id } },
                allTags = allTags,
                focusTimer = focusTimer,
                onToggleFocusTimer = { viewModel.toggleFocusTimer() },
                onToggleReveal = { viewModel.toggleRevealCard() },
                onRateCard = { viewModel.rateCurrentCard(it) },
                onScheduleExtraRepeats = { viewModel.scheduleExtraRepetitionsForCurrentCard(it) },
                onUndo = { viewModel.undoLastReview() },
                onExitSession = { viewModel.exitStudySessionEarly() },
                onDismissSummary = { viewModel.dismissStudySummary() },
                onUpdateCard = { card, imp, notes, td, susp, bm, form, ocrBad ->
                    viewModel.updateCard(card, imp, notes, td, susp, bm, form, ocrBad)
                },
                onAttachTag = { cid, tag -> viewModel.attachTag(cid, tag) },
                onDetachTag = { cid, tid -> viewModel.detachTag(cid, tid) },
                onCropDiagram = { card, l, t, r, b, note ->
                    viewModel.cropDiagramIntoCard(card, l, t, r, b, note)
                }
            )
            return@RajPdfFlashcardsTheme
        }

        // Handle Back Button for overlays
        if (overlay != OverlayRoute.None) {
            BackHandler {
                if (overlay is OverlayRoute.ImportFlow && importState.isImporting) {
                    viewModel.cancelPdfImport()
                }
                if (overlay is OverlayRoute.ImportFlow) {
                    viewModel.resetImportState()
                }
                overlay = OverlayRoute.None
            }
        }

        when (val ov = overlay) {
            OverlayRoute.ImportFlow -> {
                ImportFlowScreen(
                    state = importState,
                    existingDecks = allDecks,
                    dateFormatPattern = prefs.dateFormatPattern,
                    onResolveDuplicate = { viewModel.resolveDuplicateChoice(it) },
                    onStartPdfImport = { viewModel.startPdfImport(it) },
                    onStartImageImport = { viewModel.startImageImport(it) },
                    onCancelImport = { viewModel.cancelPdfImport() },
                    onStartStudyingDeck = { deckId ->
                        viewModel.resetImportState()
                        overlay = OverlayRoute.None
                        currentTab = MainTab.STUDY
                        viewModel.startStudySession(StudyMode.NORMAL, deckId = deckId)
                    },
                    onClose = {
                        viewModel.resetImportState()
                        overlay = OverlayRoute.None
                    }
                )
            }

            is OverlayRoute.DeckDetail -> {
                val summary = deckSummaries.firstOrNull { it.deck.id == ov.deckId }
                val deckCards = remember(allCardsWithTags, ov.deckId) {
                    allCardsWithTags.filter { it.flashcard.deckId == ov.deckId }
                }
                DeckDetailScreen(
                    summary = summary,
                    cardsWithTags = deckCards,
                    dateFormatPattern = prefs.dateFormatPattern,
                    onBack = { overlay = OverlayRoute.None },
                    onStudyDeck = { did, mode ->
                        overlay = OverlayRoute.None
                        viewModel.startStudySession(mode, deckId = did)
                    },
                    onUpdateDeck = { viewModel.updateDeck(it) },
                    onDeleteDeck = { viewModel.deleteDeck(it) },
                    onDeleteCards = { ids -> viewModel.deleteCards(ids) },
                    onAddPdfToDeck = { did ->
                        pendingAppendDeckId = did
                        pickPdfsLauncher.launch(arrayOf("application/pdf"))
                    },
                    onAddImagesToDeck = { did ->
                        pendingAppendDeckId = did
                        pickImagesLauncher.launch(arrayOf("image/*"))
                    },
                    onExportDeckCsv = { did ->
                        csvExportDeckId = did
                        exportCsvLauncher.launch("deck_${did}_flashcards.csv")
                    },
                    onOpenOriginalPdf = { docId, page ->
                        overlay = OverlayRoute.OriginalPdf(docId, page)
                    }
                )
            }

            OverlayRoute.DailyPlan -> {
                DailyPlanScreen(
                    dashboardState = dashboardState,
                    decks = allDecks,
                    cards = allCards,
                    preferences = prefs,
                    onBack = { overlay = OverlayRoute.None },
                    onStartAll = {
                        overlay = OverlayRoute.None
                        viewModel.startStudySession(StudyMode.NORMAL)
                    },
                    onStartNew = {
                        overlay = OverlayRoute.None
                        viewModel.startStudySession(StudyMode.NORMAL, onlyNew = true)
                    },
                    onStartRevisions = {
                        overlay = OverlayRoute.None
                        viewModel.startStudySession(StudyMode.NORMAL, onlyRevisions = true)
                    },
                    onPostponeCard = { viewModel.postponeCardToday(it) },
                    onUpdateCapacity = { n, r, m ->
                        viewModel.updateStudySettings(
                            dailyNewLimit = n,
                            dailyReviewLimit = r,
                            dailyCapacityMinutes = m
                        )
                    }
                )
            }

            OverlayRoute.SearchEverything -> {
                SearchEverythingScreen(
                    onSearch = { q -> viewModel.searchEverything(q) },
                    onBack = { overlay = OverlayRoute.None },
                    onOpenPdfPage = { docId, page -> overlay = OverlayRoute.OriginalPdf(docId, page) },
                    onStudyDeck = { did ->
                        overlay = OverlayRoute.None
                        viewModel.startStudySession(StudyMode.NORMAL, deckId = did)
                    }
                )
            }

            is OverlayRoute.OriginalPdf -> {
                val doc = allDocs.firstOrNull { it.id == ov.docId }
                if (doc != null) {
                    OriginalPdfViewerModal(
                        document = doc,
                        initialPage = ov.page,
                        onDismiss = { overlay = OverlayRoute.None }
                    )
                } else {
                    overlay = OverlayRoute.None
                }
            }

            OverlayRoute.None -> {
                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar {
                            MainTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentTab == tab,
                                    onClick = { currentTab = tab },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label, fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal, maxLines = 1) }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            MainTab.DASHBOARD -> {
                                DashboardScreen(
                                    state = dashboardState,
                                    dateFormatPattern = prefs.dateFormatPattern,
                                    onImportPdfClick = { pickPdfsLauncher.launch(arrayOf("application/pdf")) },
                                    onImportImagesClick = { pickImagesLauncher.launch(arrayOf("image/*")) },
                                    onStartStudyToday = { viewModel.startStudySession(prefs.defaultStudyMode) },
                                    onContinueLastSession = {
                                        val did = prefs.lastStudiedDeckId.takeIf { it > 0L }
                                        viewModel.startStudySession(prefs.lastStudyMode, deckId = did)
                                    },
                                    onOpenDailyPlan = { overlay = OverlayRoute.DailyPlan },
                                    onOpenSearch = { overlay = OverlayRoute.SearchEverything },
                                    onOpenPriorityQueue = { pType ->
                                        viewModel.startStudySession(StudyMode.NORMAL, priorityType = pType)
                                    },
                                    onOpenDeck = { did -> overlay = OverlayRoute.DeckDetail(did) },
                                    onStudyDeck = { did -> viewModel.startStudySession(StudyMode.NORMAL, deckId = did) }
                                )
                            }

                            MainTab.STUDY -> {
                                StudyHubScreen(
                                    decks = allDecks,
                                    tags = allTags,
                                    focusTimer = focusTimer,
                                    onSelectFocusPreset = { m, l -> viewModel.selectFocusPreset(m, l) },
                                    onToggleFocusTimer = { viewModel.toggleFocusTimer() },
                                    onResetFocusTimer = { viewModel.resetFocusTimer() },
                                    onStartStudyMode = { mode, did, tid ->
                                        viewModel.startStudySession(mode, deckId = did, tagId = tid)
                                    }
                                )
                            }

                            MainTab.LIBRARY -> {
                                LibraryScreen(
                                    decks = deckSummaries,
                                    tags = allTags,
                                    dateFormatPattern = prefs.dateFormatPattern,
                                    onImportPdf = { pickPdfsLauncher.launch(arrayOf("application/pdf")) },
                                    onImportImages = { pickImagesLauncher.launch(arrayOf("image/*")) },
                                    onOpenDeck = { did -> overlay = OverlayRoute.DeckDetail(did) },
                                    onStudyDeck = { did -> viewModel.startStudySession(StudyMode.NORMAL, deckId = did) },
                                    onStudyByTag = { tid -> viewModel.startStudySession(StudyMode.CUSTOM_TAG_REVISION, tagId = tid) },
                                    onOpenSearchEverything = { overlay = OverlayRoute.SearchEverything },
                                    onCreateTag = { name, col -> viewModel.createTag(name, col) },
                                    onDeleteTag = { viewModel.deleteTag(it) }
                                )
                            }

                            MainTab.ANALYTICS -> {
                                AnalyticsScreen(
                                    state = analyticsState,
                                    decks = allDecks,
                                    achievements = allAchievements,
                                    onSelectPeriod = { viewModel.setAnalyticsPeriod(it) }
                                )
                            }

                            MainTab.SETTINGS -> {
                                SettingsScreen(
                                    preferences = prefs,
                                    storageStats = storageStats,
                                    onUpdateAppearance = { tm, cp, ca, ra, fs ->
                                        viewModel.updateAppearance(tm, cp, ca, ra, fs)
                                    },
                                    onUpdateStudy = { dm, dnl, drl, dcm, sl, su, sr, sd, drc, mer, alg ->
                                        viewModel.updateStudySettings(dm, dnl, drl, dcm, sl, su, sr, sd, drc, mer, alg)
                                    },
                                    onUpdateReminder = { en, h, m, dm, su, csu, vib, sn, af ->
                                        viewModel.updateReminderSettings(en, h, m, dm, su, csu, vib, sn, af)
                                    },
                                    onUpdateMotion = { en, sens, cd ->
                                        viewModel.updateMotionSettings(en, sens, cd)
                                    },
                                    onTestReminder = { viewModel.triggerTestReminder() },
                                    onUpdateGeneral = { fd, df, lc ->
                                        viewModel.updateGeneralSettings(fd, df, lc)
                                    },
                                    onClearCache = { viewModel.clearRenderCache() },
                                    onBackupZip = { backupZipLauncher.launch("raj_pdf_flashcards_backup.zip") },
                                    onRestoreZip = { restoreZipLauncher.launch(arrayOf("application/zip", "application/octet-stream")) },
                                    onExportCsv = {
                                        csvExportDeckId = null
                                        exportCsvLauncher.launch("raj_pdf_flashcards_all_cards.csv")
                                    },
                                    onExportJson = { exportJsonLauncher.launch("raj_pdf_flashcards_history.json") }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
