package com.raj.pdfflashcards.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.raj.pdfflashcards.RajPdfFlashcardsApp
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.FlashcardWithTags
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.data.local.entity.StudySessionEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.data.pdf.PdfInspectionInfo
import com.raj.pdfflashcards.data.preferences.AppPreferences
import com.raj.pdfflashcards.data.repository.StreakInfo
import com.raj.pdfflashcards.data.repository.UndoSnapshot
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ColorThemePreset
import com.raj.pdfflashcards.domain.model.DeadlineStatus
import com.raj.pdfflashcards.domain.model.DeckDeadlineReport
import com.raj.pdfflashcards.domain.model.DuplicateAction
import com.raj.pdfflashcards.domain.model.ImportConfig
import com.raj.pdfflashcards.domain.model.ImportPhase
import com.raj.pdfflashcards.domain.model.ImportProgress
import com.raj.pdfflashcards.domain.model.ImportResult
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.domain.model.PriorityCounts
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.model.StorageStats
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.domain.model.StudySessionStats
import com.raj.pdfflashcards.domain.model.ThemeMode
import com.raj.pdfflashcards.domain.model.TodayTargetSummary
import com.raj.pdfflashcards.domain.scheduler.DeadlinePlanner
import com.raj.pdfflashcards.domain.scheduler.SpacedRepetitionEngine
import com.raj.pdfflashcards.notifications.MotionReminderService
import com.raj.pdfflashcards.notifications.ReminderScheduler
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.atomic.AtomicBoolean

enum class AnalyticsPeriod(val label: String, val days: Int?) {
    TODAY("Today", 1),
    SEVEN_DAYS("7 Days", 7),
    THIRTY_DAYS("30 Days", 30),
    ALL_TIME("All Time", null)
}

enum class PriorityQueueType {
    OVERDUE,
    IMPORTANT,
    APPROACHING_DEADLINE,
    DIFFICULT,
    DUE_TODAY,
    NEW_TODAY
}

data class DeckCardSummary(
    val deck: DeckEntity,
    val totalPages: Int,
    val totalCards: Int,
    val imageCards: Int,
    val completedCards: Int,
    val remainingCards: Int,
    val progressPercent: Float,
    val todayDueCount: Int,
    val deadlineReport: DeckDeadlineReport
)

data class DashboardUiState(
    val totalPdfs: Int = 0,
    val totalFlashcards: Int = 0,
    val totalPages: Int = 0,
    val totalImageCards: Int = 0,
    val cardsMemorized: Int = 0,
    val cardsRemaining: Int = 0,
    val overallProgressPercent: Float = 0f,
    val todayTarget: TodayTargetSummary = TodayTargetSummary(0, 0, 0, 0, 0, 0, 0, 0f, 0, 50, false),
    val deadlineReports: List<DeckDeadlineReport> = emptyList(),
    val priorityCounts: PriorityCounts = PriorityCounts(0, 0, 0, 0, 0, 0),
    val streakInfo: StreakInfo = StreakInfo(0, 0, 0, emptyMap()),
    val totalStudyMinutes: Int = 0,
    val weeklyActiveDays: Int = 0,
    val smartRecommendations: List<String> = emptyList(),
    val motivationalMessage: String = "Import your first PDF to turn every page into lasting knowledge.",
    val lastStudiedDeckName: String? = null
)

data class QueuedStudyItem(
    val card: FlashcardEntity,
    val isExtraRep: Boolean = false
)

data class StudySessionUiState(
    val isActive: Boolean = false,
    val sessionId: Long? = null,
    val studyMode: StudyMode = StudyMode.NORMAL,
    val deckId: Long? = null,
    val queue: List<QueuedStudyItem> = emptyList(),
    val currentIndex: Int = 0,
    val currentCardTags: List<TagEntity> = emptyList(),
    val intervalPreviews: Map<ReviewRating, String> = emptyMap(),
    val isRevealed: Boolean = false,
    val cardStartedAtMs: Long = System.currentTimeMillis(),
    val sessionStartedAtMs: Long = System.currentTimeMillis(),
    val cardsViewed: Int = 0,
    val cardsReviewed: Int = 0,
    val newCardsCompleted: Int = 0,
    val revisionCardsCompleted: Int = 0,
    val rememberedCount: Int = 0,
    val hardCount: Int = 0,
    val forgottenCount: Int = 0,
    val extraRepsCompleted: Int = 0,
    val undoStack: List<UndoSnapshot> = emptyList(),
    val showRepeatPromptForCard: FlashcardEntity? = null,
    val lastScheduledExtraMsg: String? = null,
    val completedSummary: StudySessionStats? = null
) {
    val currentItem: QueuedStudyItem? get() = queue.getOrNull(currentIndex)
}

data class ImportUiState(
    val pendingPdfUris: List<Uri> = emptyList(),
    val pendingImageUris: List<Uri> = emptyList(),
    val preselectedDeckId: Long? = null,
    val currentInspection: PdfInspectionInfo? = null,
    val isInspecting: Boolean = false,
    val duplicateActionNeeded: Boolean = false,
    val chosenDuplicateAction: DuplicateAction = DuplicateAction.IMPORT_SEPARATE,
    val isImporting: Boolean = false,
    val progress: ImportProgress = ImportProgress(),
    val lastResult: ImportResult? = null,
    val errorMessage: String? = null
)

data class FocusTimerUiState(
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val label: String = "Pomodoro Focus"
)

data class AnalyticsUiState(
    val period: AnalyticsPeriod = AnalyticsPeriod.SEVEN_DAYS,
    val totalReviews: Int = 0,
    val rememberedCount: Int = 0,
    val hardCount: Int = 0,
    val forgottenCount: Int = 0,
    val accuracyPercent: Float = 0f,
    val forgottenPercent: Float = 0f,
    val studyMinutesInPeriod: Int = 0,
    val dailyMinutesSeries: List<Pair<String, Int>> = emptyList(),
    val statusDistribution: Map<MemorizationStatus, Int> = emptyMap(),
    val deckProgress: List<DeckCardSummary> = emptyList(),
    val tagProgress: List<Triple<TagEntity, Int, Int>> = emptyList(),
    val streakInfo: StreakInfo = StreakInfo(0, 0, 0, emptyMap()),
    val dailyChallengeTarget: Int = 20,
    val dailyChallengeDone: Int = 0
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as RajPdfFlashcardsApp
    val repository = app.repository
    val settingsStore = app.settingsDataStore
    val pdfEngine = app.pdfImportEngine
    val backupManager = app.backupManager

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppPreferences())

    val allDecks: StateFlow<List<DeckEntity>> = repository.allDecks
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allDocuments: StateFlow<List<PdfDocumentEntity>> = repository.allDocuments
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allFlashcards: StateFlow<List<FlashcardEntity>> = repository.allFlashcards
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allFlashcardsWithTags: StateFlow<List<FlashcardWithTags>> = repository.allFlashcardsWithTags
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allTags: StateFlow<List<TagEntity>> = repository.allTags
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allReviews: StateFlow<List<ReviewHistoryEntity>> = repository.allReviews
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allSessions: StateFlow<List<StudySessionEntity>> = repository.allSessions
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val allAchievements: StateFlow<List<AchievementEntity>> = repository.allAchievements
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _postponedTodayIds = MutableStateFlow<Set<Long>>(emptySet())

    val deckSummaries: StateFlow<List<DeckCardSummary>> = combine(
        allDecks,
        allDocuments,
        allFlashcards,
        preferences
    ) { decks, docs, cards, prefs ->
        val now = System.currentTimeMillis()
        val todayEnd = SpacedRepetitionEngine.endOfDayMillis(now)
        val docsByDeck = docs.groupBy { it.deckId }
        val cardsByDeck = cards.groupBy { it.deckId }

        decks.map { deck ->
            val deckCards = cardsByDeck[deck.id].orEmpty()
            val deckDocs = docsByDeck[deck.id].orEmpty()
            val totalPages = deckDocs.sumOf { it.pageCount }
            val imageCards = deckCards.count { it.cardType != CardType.PDF_PAGE }
            val completed = deckCards.count { it.firstStudiedAt != null || it.reviewCount > 0 }
            val remaining = (deckCards.size - completed).coerceAtLeast(0)
            val pct = if (deckCards.isEmpty()) 0f else (completed.toFloat() / deckCards.size) * 100f
            val due = deckCards.count { !it.isSuspended && (it.nextReviewAt in 1..todayEnd || it.reviewCount == 0) }
            val deadlineReport = DeadlinePlanner.calculateDeckDeadlineReport(
                deck = deck,
                cards = deckCards,
                dailyCapacityCards = prefs.dailyNewLimit,
                nowMs = now
            )
            DeckCardSummary(
                deck = deck,
                totalPages = totalPages,
                totalCards = deckCards.size,
                imageCards = imageCards,
                completedCards = completed,
                remainingCards = remaining,
                progressPercent = pct,
                todayDueCount = due,
                deadlineReport = deadlineReport
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val dashboardState: StateFlow<DashboardUiState> = combine(
        allDecks,
        allDocuments,
        allFlashcards,
        allReviews,
        allSessions,
        preferences,
        _postponedTodayIds
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val decks = values[0] as List<DeckEntity>
        @Suppress("UNCHECKED_CAST")
        val docs = values[1] as List<PdfDocumentEntity>
        @Suppress("UNCHECKED_CAST")
        val cards = values[2] as List<FlashcardEntity>
        @Suppress("UNCHECKED_CAST")
        val reviews = values[3] as List<ReviewHistoryEntity>
        @Suppress("UNCHECKED_CAST")
        val sessions = values[4] as List<StudySessionEntity>
        val prefs = values[5] as AppPreferences
        @Suppress("UNCHECKED_CAST")
        val postponed = values[6] as Set<Long>

        val now = System.currentTimeMillis()
        val todayStart = SpacedRepetitionEngine.startOfDayMillis(now)
        val todayReviews = reviews.filter { it.reviewedAt >= todayStart }
        val activeDeckIds = decks.filter { !it.isArchived }.map { it.id }.toSet()
        val activeCards = cards.filter { it.deckId in activeDeckIds }

        val totalPages = docs.sumOf { it.pageCount }
        val totalImageCards = activeCards.count { it.cardType != CardType.PDF_PAGE }
        val memorized = activeCards.count { it.firstStudiedAt != null || it.reviewCount > 0 }
        val remaining = (activeCards.size - memorized).coerceAtLeast(0)
        val progressPct = if (activeCards.isEmpty()) 0f else (memorized.toFloat() / activeCards.size) * 100f

        val todayTarget = DeadlinePlanner.calculateTodayTarget(
            decks = decks,
            cards = cards,
            todayReviews = todayReviews,
            dailyNewLimit = prefs.dailyNewLimit,
            dailyReviewLimit = prefs.dailyReviewLimit,
            dailyCapacityMinutes = prefs.dailyCapacityMinutes,
            postponedCardIds = postponed,
            nowMs = now
        )
        val priorityCounts = DeadlinePlanner.calculatePriorityCounts(decks, cards, now)
        val cardsByDeck = cards.groupBy { it.deckId }
        val deadlineReports = decks.filter { !it.isArchived }.map { deck ->
            DeadlinePlanner.calculateDeckDeadlineReport(
                deck = deck,
                cards = cardsByDeck[deck.id].orEmpty(),
                dailyCapacityCards = prefs.dailyNewLimit,
                nowMs = now
            )
        }

        val streakInfo = computeStreakSync(reviews)
        val totalMinutes = (sessions.sumOf { it.durationMs } / 60_000L).toInt()
        val sevenDaysAgoEpoch = LocalDate.now().minusDays(6).toEpochDay()
        val weeklyActiveDays = streakInfo.activityByEpochDay.count { (day, count) ->
            day >= sevenDaysAgoEpoch && count > 0
        }

        val recommendations = buildRecommendations(decks, cards, deadlineReports, priorityCounts)
        val motivation = pickMotivationalMessage(memorized, activeCards.size, todayTarget, streakInfo.currentStreak)
        val lastDeckName = decks.firstOrNull { it.id == prefs.lastStudiedDeckId }?.name

        DashboardUiState(
            totalPdfs = docs.size,
            totalFlashcards = activeCards.size,
            totalPages = totalPages,
            totalImageCards = totalImageCards,
            cardsMemorized = memorized,
            cardsRemaining = remaining,
            overallProgressPercent = progressPct,
            todayTarget = todayTarget,
            deadlineReports = deadlineReports,
            priorityCounts = priorityCounts,
            streakInfo = streakInfo,
            totalStudyMinutes = totalMinutes,
            weeklyActiveDays = weeklyActiveDays,
            smartRecommendations = recommendations,
            motivationalMessage = motivation,
            lastStudiedDeckName = lastDeckName
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DashboardUiState())

    private val _analyticsPeriod = MutableStateFlow(AnalyticsPeriod.SEVEN_DAYS)
    val analyticsPeriod: StateFlow<AnalyticsPeriod> = _analyticsPeriod.asStateFlow()

    val analyticsState: StateFlow<AnalyticsUiState> = combine(
        _analyticsPeriod,
        allReviews,
        allSessions,
        allFlashcardsWithTags,
        deckSummaries
    ) { period, reviews, sessions, cardsWithTags, summaries ->
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val cutoffMs = period.days?.let { d ->
            LocalDate.now(zone).minusDays((d - 1).toLong()).atStartOfDay(zone).toInstant().toEpochMilli()
        } ?: 0L

        val filteredReviews = reviews.filter { it.reviewedAt >= cutoffMs }
        val filteredSessions = sessions.filter { it.startTimeMs >= cutoffMs }
        val totalRev = filteredReviews.size
        val remembered = filteredReviews.count { it.rating == ReviewRating.GOOD || it.rating == ReviewRating.EASY }
        val hard = filteredReviews.count { it.rating == ReviewRating.HARD }
        val forgotten = filteredReviews.count { it.rating == ReviewRating.AGAIN }
        val accuracy = if (totalRev == 0) 0f else ((remembered + hard).toFloat() / totalRev) * 100f
        val forgottenPct = if (totalRev == 0) 0f else (forgotten.toFloat() / totalRev) * 100f
        val minutesInPeriod = (filteredSessions.sumOf { it.durationMs } / 60_000L).toInt()

        val chartDays = (period.days ?: 14).coerceIn(7, 30)
        val today = LocalDate.now(zone)
        val minutesByDate = filteredSessions.groupBy {
            Instant.ofEpochMilli(it.startTimeMs).atZone(zone).toLocalDate()
        }.mapValues { (_, list) -> (list.sumOf { it.durationMs } / 60_000L).toInt().coerceAtLeast(if (list.isNotEmpty()) 1 else 0) }

        val dailySeries = (chartDays - 1 downTo 0).map { offset ->
            val date = today.minusDays(offset.toLong())
            val label = "${date.dayOfMonth}/${date.monthValue}"
            label to (minutesByDate[date] ?: 0)
        }

        val statusDist = cardsWithTags.groupingBy {
            SpacedRepetitionEngine.computeStatus(it.flashcard, now)
        }.eachCount()

        val tagBuckets = mutableMapOf<Long, Triple<TagEntity, Int, Int>>() // tag -> (tag, total, studied)
        for (cwt in cardsWithTags) {
            val studied = cwt.flashcard.firstStudiedAt != null || cwt.flashcard.reviewCount > 0
            for (tag in cwt.tags) {
                val cur = tagBuckets[tag.id]
                if (cur == null) {
                    tagBuckets[tag.id] = Triple(tag, 1, if (studied) 1 else 0)
                } else {
                    tagBuckets[tag.id] = Triple(tag, cur.second + 1, cur.third + if (studied) 1 else 0)
                }
            }
        }

        val todayStart = SpacedRepetitionEngine.startOfDayMillis(now)
        val todayDone = reviews.count { it.reviewedAt >= todayStart }
        val challengeTarget = 20

        AnalyticsUiState(
            period = period,
            totalReviews = totalRev,
            rememberedCount = remembered,
            hardCount = hard,
            forgottenCount = forgotten,
            accuracyPercent = accuracy,
            forgottenPercent = forgottenPct,
            studyMinutesInPeriod = minutesInPeriod,
            dailyMinutesSeries = dailySeries,
            statusDistribution = statusDist,
            deckProgress = summaries,
            tagProgress = tagBuckets.values.toList(),
            streakInfo = computeStreakSync(reviews),
            dailyChallengeTarget = challengeTarget,
            dailyChallengeDone = todayDone
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, AnalyticsUiState())

    private val _studyState = MutableStateFlow(StudySessionUiState())
    val studyState: StateFlow<StudySessionUiState> = _studyState.asStateFlow()

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _focusTimer = MutableStateFlow(FocusTimerUiState())
    val focusTimer: StateFlow<FocusTimerUiState> = _focusTimer.asStateFlow()

    private val _storageStats = MutableStateFlow(StorageStats(0, 0, 0, 0))
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var importCancelFlag = AtomicBoolean(false)
    private var importJob: Job? = null
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            val today = SpacedRepetitionEngine.epochDay()
            repository.db.dailyPlanDao().observePlan(today).collect { plan ->
                val ids = plan?.postponedCardIdsCsv
                    ?.split(',')
                    ?.mapNotNull { it.toLongOrNull() }
                    ?.toSet()
                    ?: emptySet()
                _postponedTodayIds.value = ids
            }
        }
        refreshStorageStats()
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun setBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun setAnalyticsPeriod(period: AnalyticsPeriod) {
        _analyticsPeriod.value = period
    }

    // --- Onboarding & Settings ---
    fun completeOnboarding() = viewModelScope.launch {
        settingsStore.setOnboardingCompleted(true)
    }

    fun updateAppearance(
        themeMode: ThemeMode? = null,
        colorTheme: ColorThemePreset? = null,
        cardAnimations: Boolean? = null,
        reducedAnimations: Boolean? = null,
        fontScale: Float? = null
    ) = viewModelScope.launch {
        settingsStore.updateAppearance(themeMode, colorTheme, cardAnimations, reducedAnimations, fontScale)
    }

    fun updateStudySettings(
        defaultStudyMode: StudyMode? = null,
        dailyNewLimit: Int? = null,
        dailyReviewLimit: Int? = null,
        dailyCapacityMinutes: Int? = null,
        swipeLeft: ReviewRating? = null,
        swipeUp: ReviewRating? = null,
        swipeRight: ReviewRating? = null,
        swipeDown: ReviewRating? = null,
        defaultRepeatCount: Int? = null,
        maxExtraRepetitions: Int? = null,
        algorithm: SchedulerAlgorithm? = null
    ) = viewModelScope.launch {
        settingsStore.updateStudySettings(
            defaultStudyMode, dailyNewLimit, dailyReviewLimit, dailyCapacityMinutes,
            swipeLeft, swipeUp, swipeRight, swipeDown, defaultRepeatCount, maxExtraRepetitions, algorithm
        )
    }

    fun updateReminderSettings(
        enabled: Boolean? = null,
        hour: Int? = null,
        minute: Int? = null,
        daysMask: Int? = null,
        soundUri: String? = null,
        clearSoundUri: Boolean = false,
        vibrate: Boolean? = null,
        snoozeMinutes: Int? = null,
        additionalFreqHours: Int? = null
    ) = viewModelScope.launch {
        settingsStore.updateReminderSettings(
            enabled, hour, minute, daysMask, soundUri, clearSoundUri, vibrate, snoozeMinutes, additionalFreqHours
        )
        val updated = settingsStore.preferencesFlow.first()
        ReminderScheduler.scheduleFromPreferences(app, updated)
    }

    fun updateMotionSettings(
        enabled: Boolean? = null,
        sensitivity: Float? = null,
        cooldownMinutes: Int? = null
    ) = viewModelScope.launch {
        settingsStore.updateMotionSettings(enabled, sensitivity, cooldownMinutes)
        if (enabled == true) {
            MotionReminderService.start(app)
        } else if (enabled == false) {
            MotionReminderService.stop(app)
        }
    }

    fun triggerTestReminder() = viewModelScope.launch {
        val prefs = preferences.value
        val due = dashboardState.value.todayTarget.remainingToday
        ReminderScheduler.showReminderNotification(
            context = app,
            dueCount = due.coerceAtLeast(1),
            isMotionTriggered = false,
            soundUriString = prefs.reminderSoundUri,
            vibrate = prefs.reminderVibrate
        )
    }

    fun updateGeneralSettings(
        firstDayOfWeek: Int? = null,
        dateFormatPattern: String? = null,
        languageCode: String? = null
    ) = viewModelScope.launch {
        settingsStore.updateGeneralSettings(firstDayOfWeek, dateFormatPattern, languageCode)
    }

    // --- PDF & Image Import ---
    fun preparePdfImport(uris: List<Uri>, targetDeckId: Long? = null) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importState.update {
                ImportUiState(pendingPdfUris = uris, preselectedDeckId = targetDeckId, isInspecting = true)
            }
            runCatching {
                pdfEngine.inspectPdfUri(uris.first())
            }.onSuccess { info ->
                _importState.update {
                    it.copy(
                        isInspecting = false,
                        currentInspection = info,
                        duplicateActionNeeded = info.duplicateDocument != null
                    )
                }
            }.onFailure { err ->
                _importState.update {
                    it.copy(
                        isInspecting = false,
                        errorMessage = err.localizedMessage ?: "Failed to inspect PDF."
                    )
                }
            }
        }
    }

    fun resolveDuplicateChoice(action: DuplicateAction) {
        _importState.update {
            it.copy(duplicateActionNeeded = false, chosenDuplicateAction = action)
        }
    }

    fun startPdfImport(config: ImportConfig) {
        val uris = _importState.value.pendingPdfUris
        val inspection = _importState.value.currentInspection
        if (uris.isEmpty()) return
        val dupAction = _importState.value.chosenDuplicateAction
        importCancelFlag = AtomicBoolean(false)

        importJob?.cancel()
        importJob = viewModelScope.launch {
            var lastResult: ImportResult? = null
            _importState.update {
                it.copy(
                    isImporting = true,
                    errorMessage = null,
                    lastResult = null,
                    progress = ImportProgress(ImportPhase.PREPARING, config.pdfDisplayName)
                )
            }

            // Support multi-PDF queue sequentially using shared configuration
            for ((idx, uri) in uris.withIndex()) {
                if (importCancelFlag.get()) break
                val effectiveInspection = if (idx == 0 && inspection != null) {
                    inspection
                } else {
                    runCatching { pdfEngine.inspectPdfUri(uri) }.getOrNull()
                }
                val perFileConfig = if (idx == 0) {
                    config
                } else {
                    val name = effectiveInspection?.displayName ?: pdfEngine.resolveDisplayName(uri)
                    config.copy(
                        pdfDisplayName = name,
                        deckName = if (uris.size > 1 && lastResult != null) config.deckName else name.removeSuffix(".pdf"),
                        existingDeckIdToAppend = lastResult?.deckId ?: config.existingDeckIdToAppend
                    )
                }
                pdfEngine.importPdf(
                    uri = uri,
                    config = perFileConfig,
                    duplicateAction = if (idx == 0) dupAction else DuplicateAction.IMPORT_SEPARATE,
                    existingDuplicateDoc = if (idx == 0) inspection?.duplicateDocument else null,
                    cancelFlag = importCancelFlag,
                    onComplete = { res ->
                        lastResult = if (lastResult == null) res else res.copy(
                            pdfPages = lastResult!!.pdfPages + res.pdfPages,
                            pageCardsCreated = lastResult!!.pageCardsCreated + res.pageCardsCreated,
                            imagesExtracted = lastResult!!.imagesExtracted + res.imagesExtracted,
                            imageCardsCreated = lastResult!!.imageCardsCreated + res.imageCardsCreated,
                            ocrPagesProcessed = lastResult!!.ocrPagesProcessed + res.ocrPagesProcessed,
                            totalCardsCreated = lastResult!!.totalCardsCreated + res.totalCardsCreated
                        )
                    }
                ).collect { progress ->
                    _importState.update { it.copy(progress = progress) }
                }
            }

            _importState.update {
                it.copy(
                    isImporting = false,
                    lastResult = lastResult,
                    pendingPdfUris = emptyList()
                )
            }
            refreshStorageStats()
        }
    }

    fun cancelPdfImport() {
        importCancelFlag.set(true)
        importJob?.cancel()
        _importState.update {
            it.copy(
                isImporting = false,
                progress = it.progress.copy(phase = ImportPhase.CANCELLED)
            )
        }
    }

    fun prepareImageImport(uris: List<Uri>, targetDeckId: Long? = null) {
        if (uris.isEmpty()) return
        _importState.value = ImportUiState(pendingImageUris = uris, preselectedDeckId = targetDeckId)
    }

    fun startImageImport(config: ImportConfig) {
        val uris = _importState.value.pendingImageUris
        if (uris.isEmpty()) return
        viewModelScope.launch {
            _importState.update { it.copy(isImporting = true, errorMessage = null) }
            runCatching {
                pdfEngine.importImages(uris, config)
            }.onSuccess { res ->
                _importState.update {
                    it.copy(
                        isImporting = false,
                        lastResult = res,
                        pendingImageUris = emptyList(),
                        progress = ImportProgress(ImportPhase.DONE, config.deckName, res.totalCardsCreated, res.totalCardsCreated)
                    )
                }
                refreshStorageStats()
            }.onFailure { err ->
                _importState.update {
                    it.copy(isImporting = false, errorMessage = err.localizedMessage ?: "Image import failed.")
                }
            }
        }
    }

    fun resetImportState() {
        _importState.value = ImportUiState()
    }

    // --- Study Engine ---
    fun startStudySession(
        mode: StudyMode,
        deckId: Long? = null,
        tagId: Long? = null,
        priorityType: PriorityQueueType? = null,
        onlyNew: Boolean = false,
        onlyRevisions: Boolean = false
    ) {
        viewModelScope.launch {
            val prefs = preferences.value
            val decks = allDecks.value
            val decksById = decks.associateBy { it.id }
            val activeDeckIds = decks.filter { !it.isArchived }.map { it.id }.toSet()
            val allCardsWithTags = allFlashcardsWithTags.value
            val now = System.currentTimeMillis()
            val todayStart = SpacedRepetitionEngine.startOfDayMillis(now)
            val todayEnd = SpacedRepetitionEngine.endOfDayMillis(now)
            val todayEpochDay = SpacedRepetitionEngine.epochDay(now)
            val postponed = _postponedTodayIds.value

            val basePool = allCardsWithTags.filter { cwt ->
                val c = cwt.flashcard
                !c.isSuspended &&
                    c.deckId in activeDeckIds &&
                    c.id !in postponed &&
                    (deckId == null || c.deckId == deckId)
            }

            val filteredCards: List<FlashcardEntity> = when {
                priorityType != null -> when (priorityType) {
                    PriorityQueueType.OVERDUE -> basePool.map { it.flashcard }
                        .filter { it.nextReviewAt in 1 until todayStart }
                    PriorityQueueType.IMPORTANT -> basePool.map { it.flashcard }
                        .filter { it.importance.level >= ImportanceLevel.IMPORTANT.level }
                    PriorityQueueType.APPROACHING_DEADLINE -> basePool.map { it.flashcard }
                        .filter { c ->
                            val td = c.targetDateEpochDay ?: decksById[c.deckId]?.targetDateEpochDay
                            td != null && (td - todayEpochDay) <= 7
                        }
                    PriorityQueueType.DIFFICULT -> basePool.map { it.flashcard }
                        .filter {
                            SpacedRepetitionEngine.computeStatus(it, now) == MemorizationStatus.DIFFICULT ||
                                it.forgottenCount >= 2 || it.difficulty >= 7.0
                        }
                    PriorityQueueType.DUE_TODAY -> basePool.map { it.flashcard }
                        .filter { it.nextReviewAt in todayStart..todayEnd }
                    PriorityQueueType.NEW_TODAY -> basePool.map { it.flashcard }
                        .filter { it.firstStudiedAt == null && it.reviewCount == 0 }
                }.let { SpacedRepetitionEngine.sortByPriority(it, decksById, now) }

                onlyNew -> SpacedRepetitionEngine.sortByPriority(
                    basePool.map { it.flashcard }.filter { it.firstStudiedAt == null && it.reviewCount == 0 },
                    decksById,
                    now
                ).take(prefs.dailyNewLimit)

                onlyRevisions -> SpacedRepetitionEngine.sortByPriority(
                    basePool.map { it.flashcard }.filter { it.reviewCount > 0 && it.nextReviewAt in 1..todayEnd },
                    decksById,
                    now
                ).take(prefs.dailyReviewLimit)

                else -> when (mode) {
                    StudyMode.NORMAL -> DeadlinePlanner.buildDailyStudyQueue(
                        decks = decks,
                        cards = basePool.map { it.flashcard },
                        dailyNewLimit = prefs.dailyNewLimit,
                        dailyReviewLimit = prefs.dailyReviewLimit,
                        postponedCardIds = postponed,
                        deckFilterId = deckId,
                        nowMs = now
                    )
                    StudyMode.IMPORTANT_ONLY -> SpacedRepetitionEngine.sortByPriority(
                        basePool.map { it.flashcard }.filter { it.importance.level >= ImportanceLevel.IMPORTANT.level },
                        decksById, now
                    )
                    StudyMode.OVERDUE_ONLY -> SpacedRepetitionEngine.sortByPriority(
                        basePool.map { it.flashcard }.filter { it.nextReviewAt in 1 until todayStart },
                        decksById, now
                    )
                    StudyMode.DIFFICULT_ONLY -> SpacedRepetitionEngine.sortByPriority(
                        basePool.map { it.flashcard }.filter {
                            SpacedRepetitionEngine.computeStatus(it, now) == MemorizationStatus.DIFFICULT ||
                                it.forgottenCount >= 2 || it.difficulty >= 7.0
                        },
                        decksById, now
                    )
                    StudyMode.IMAGE_REVISION -> SpacedRepetitionEngine.sortByPriority(
                        basePool.map { it.flashcard }.filter { it.cardType != CardType.PDF_PAGE },
                        decksById, now
                    )
                    StudyMode.PDF_PAGE_REVISION -> basePool.map { it.flashcard }
                        .filter { it.cardType == CardType.PDF_PAGE }
                        .sortedWith(compareBy({ it.deckId }, { it.sourcePageNumber }))
                    StudyMode.FORMULA_REVISION -> basePool
                        .filter { cwt -> cwt.flashcard.isFormula || cwt.tags.any { it.name.equals("Formula", true) } }
                        .map { it.flashcard }
                    StudyMode.CUSTOM_TAG_REVISION -> if (tagId != null) {
                        basePool.filter { cwt -> cwt.tags.any { it.id == tagId } }.map { it.flashcard }
                    } else {
                        basePool.filter { it.tags.isNotEmpty() }.map { it.flashcard }
                    }
                    StudyMode.TARGET_DATE_REVISION -> basePool.map { it.flashcard }
                        .sortedBy { it.targetDateEpochDay ?: decksById[it.deckId]?.targetDateEpochDay ?: Long.MAX_VALUE }
                    StudyMode.RANDOM_REVISION -> basePool.map { it.flashcard }.shuffled()
                }
            }

            if (filteredCards.isEmpty()) {
                _statusBanner.value = "No cards match this study filter right now."
                return@launch
            }

            val sessionId = repository.startStudySession(deckId, mode)
            settingsStore.saveLastSession(deckId ?: -1L, mode)

            val queueItems = filteredCards.map { QueuedStudyItem(it, isExtraRep = false) }
            val firstCard = queueItems.first().card
            val firstTags = allCardsWithTags.firstOrNull { it.flashcard.id == firstCard.id }?.tags.orEmpty()

            _studyState.value = StudySessionUiState(
                isActive = true,
                sessionId = sessionId,
                studyMode = mode,
                deckId = deckId,
                queue = queueItems,
                currentIndex = 0,
                currentCardTags = firstTags,
                intervalPreviews = SpacedRepetitionEngine.previewIntervals(firstCard, prefs.schedulerAlgorithm, now),
                cardStartedAtMs = now,
                sessionStartedAtMs = now,
                cardsViewed = 1
            )
        }
    }

    fun toggleRevealCard() {
        _studyState.update { it.copy(isRevealed = !it.isRevealed) }
    }

    fun rateCurrentCard(rating: ReviewRating) {
        val state = _studyState.value
        val item = state.currentItem ?: return
        val prefs = preferences.value
        val now = System.currentTimeMillis()
        val responseTime = (now - state.cardStartedAtMs).coerceAtLeast(300L)
        val wasNew = item.card.firstStudiedAt == null && item.card.reviewCount == 0

        viewModelScope.launch {
            val (updatedCard, undoSnapshot) = repository.submitReview(
                card = item.card,
                rating = rating,
                algorithm = prefs.schedulerAlgorithm,
                sessionId = state.sessionId,
                responseTimeMs = responseTime,
                wasExtraRep = item.isExtraRep
            )

            // If marked AGAIN, also automatically re-queue once in the current session so user immediately re-practices it!
            val mutableQueue = state.queue.toMutableList()
            if (rating == ReviewRating.AGAIN && state.queue.size - state.currentIndex > 1) {
                val reinsertPos = (state.currentIndex + 3).coerceAtMost(mutableQueue.size)
                mutableQueue.add(reinsertPos, QueuedStudyItem(updatedCard, isExtraRep = false))
            }

            val nextIndex = state.currentIndex + 1
            val newRemembered = state.rememberedCount + if (rating == ReviewRating.GOOD || rating == ReviewRating.EASY) 1 else 0
            val newHard = state.hardCount + if (rating == ReviewRating.HARD) 1 else 0
            val newForgotten = state.forgottenCount + if (rating == ReviewRating.AGAIN) 1 else 0
            val newExtraReps = state.extraRepsCompleted + if (item.isExtraRep) 1 else 0

            val nextItem = mutableQueue.getOrNull(nextIndex)
            if (nextItem == null) {
                val finished = repository.finishStudySession(
                    sessionId = state.sessionId ?: return@launch,
                    cardsViewed = state.cardsViewed,
                    cardsReviewed = state.cardsReviewed + 1,
                    remembered = newRemembered,
                    hard = newHard,
                    forgotten = newForgotten,
                    extraReps = newExtraReps,
                    newCompleted = state.newCardsCompleted + if (wasNew) 1 else 0,
                    revCompleted = state.revisionCardsCompleted + if (!wasNew) 1 else 0
                )
                val accuracy = if (state.cardsReviewed + 1 == 0) 0f else {
                    ((newRemembered + newHard).toFloat() / (state.cardsReviewed + 1)) * 100f
                }
                val summary = StudySessionStats(
                    cardsReviewed = state.cardsReviewed + 1,
                    newCards = state.newCardsCompleted + if (wasNew) 1 else 0,
                    remembered = newRemembered,
                    hard = newHard,
                    forgotten = newForgotten,
                    extraRepetitions = newExtraReps,
                    durationMs = finished?.durationMs ?: (now - state.sessionStartedAtMs),
                    accuracyPercent = accuracy,
                    nextDueDescription = "Next review: ${SpacedRepetitionEngine.formatInterval(updatedCard.intervalDays)}",
                    dailyTargetPercent = dashboardState.value.todayTarget.completionPercent
                )
                _studyState.update {
                    it.copy(
                        isActive = false,
                        queue = mutableQueue,
                        cardsReviewed = it.cardsReviewed + 1,
                        rememberedCount = newRemembered,
                        hardCount = newHard,
                        forgottenCount = newForgotten,
                        extraRepsCompleted = newExtraReps,
                        undoStack = it.undoStack + undoSnapshot,
                        completedSummary = summary
                    )
                }
            } else {
                val nextTags = repository.db.flashcardDao().getCardWithTagsById(nextItem.card.id)?.tags.orEmpty()
                _studyState.update {
                    it.copy(
                        queue = mutableQueue,
                        currentIndex = nextIndex,
                        currentCardTags = nextTags,
                        intervalPreviews = SpacedRepetitionEngine.previewIntervals(nextItem.card, prefs.schedulerAlgorithm, now),
                        isRevealed = false,
                        cardStartedAtMs = now,
                        cardsViewed = it.cardsViewed + 1,
                        cardsReviewed = it.cardsReviewed + 1,
                        newCardsCompleted = it.newCardsCompleted + if (wasNew) 1 else 0,
                        revisionCardsCompleted = it.revisionCardsCompleted + if (!wasNew) 1 else 0,
                        rememberedCount = newRemembered,
                        hardCount = newHard,
                        forgottenCount = newForgotten,
                        extraRepsCompleted = newExtraReps,
                        undoStack = it.undoStack + undoSnapshot,
                        lastScheduledExtraMsg = null
                    )
                }
            }
        }
    }

    /**
     * Schedules N additional appearances of the current (or just-reviewed) card into the active queue,
     * spaced out so the user actually practices it N more times while respecting maxExtraRepetitions.
     */
    fun scheduleExtraRepetitionsForCurrentCard(requestedCount: Int) {
        val state = _studyState.value
        val item = state.currentItem ?: return
        val maxLimit = preferences.value.maxExtraRepetitions
        val existingExtraInQueue = state.queue.drop(state.currentIndex + 1)
            .count { it.card.id == item.card.id && it.isExtraRep }
        val allowedAdditional = (maxLimit - existingExtraInQueue).coerceAtLeast(0)
        val actualCount = requestedCount.coerceIn(0, allowedAdditional)
        if (actualCount <= 0) {
            _statusBanner.value = "Max repeat limit ($maxLimit) reached for this card."
            return
        }

        viewModelScope.launch {
            val updated = repository.setExtraRepetitions(item.card.id, existingExtraInQueue + actualCount) ?: item.card
            val mutableQueue = state.queue.toMutableList()
            mutableQueue[state.currentIndex] = item.copy(card = updated)

            // Space each extra repetition 2..3 slots apart across the remaining queue
            var insertOffset = 2
            repeat(actualCount) {
                val pos = (state.currentIndex + insertOffset).coerceAtMost(mutableQueue.size)
                mutableQueue.add(pos, QueuedStudyItem(card = updated, isExtraRep = true))
                insertOffset += 3
            }

            _studyState.update {
                it.copy(
                    queue = mutableQueue,
                    lastScheduledExtraMsg = "Scheduled $actualCount extra revision(s) in this session."
                )
            }
        }
    }

    fun undoLastReview() {
        val state = _studyState.value
        val lastUndo = state.undoStack.lastOrNull() ?: return
        viewModelScope.launch {
            val restored = repository.undoReview(lastUndo)
            val prevIndex = (state.currentIndex - 1).coerceAtLeast(0)
            val mutableQueue = state.queue.toMutableList()
            if (prevIndex < mutableQueue.size) {
                mutableQueue[prevIndex] = mutableQueue[prevIndex].copy(card = restored)
            }
            val tags = repository.db.flashcardDao().getCardWithTagsById(restored.id)?.tags.orEmpty()
            _studyState.update {
                it.copy(
                    isActive = true,
                    completedSummary = null,
                    queue = mutableQueue,
                    currentIndex = prevIndex,
                    currentCardTags = tags,
                    intervalPreviews = SpacedRepetitionEngine.previewIntervals(restored, preferences.value.schedulerAlgorithm),
                    isRevealed = false,
                    cardsReviewed = (it.cardsReviewed - 1).coerceAtLeast(0),
                    undoStack = it.undoStack.dropLast(1)
                )
            }
        }
    }

    fun exitStudySessionEarly() {
        val state = _studyState.value
        val sid = state.sessionId
        viewModelScope.launch {
            if (sid != null && state.cardsReviewed > 0) {
                val finished = repository.finishStudySession(
                    sessionId = sid,
                    cardsViewed = state.cardsViewed,
                    cardsReviewed = state.cardsReviewed,
                    remembered = state.rememberedCount,
                    hard = state.hardCount,
                    forgotten = state.forgottenCount,
                    extraReps = state.extraRepsCompleted,
                    newCompleted = state.newCardsCompleted,
                    revCompleted = state.revisionCardsCompleted
                )
                val accuracy = ((state.rememberedCount + state.hardCount).toFloat() / state.cardsReviewed) * 100f
                _studyState.update {
                    it.copy(
                        isActive = false,
                        completedSummary = StudySessionStats(
                            cardsReviewed = state.cardsReviewed,
                            newCards = state.newCardsCompleted,
                            remembered = state.rememberedCount,
                            hard = state.hardCount,
                            forgotten = state.forgottenCount,
                            extraRepetitions = state.extraRepsCompleted,
                            durationMs = finished?.durationMs ?: (System.currentTimeMillis() - state.sessionStartedAtMs),
                            accuracyPercent = accuracy,
                            nextDueDescription = "Session saved",
                            dailyTargetPercent = dashboardState.value.todayTarget.completionPercent
                        )
                    )
                }
            } else {
                repository.isActivelyStudying.set(false)
                _studyState.value = StudySessionUiState()
            }
        }
    }

    fun dismissStudySummary() {
        _studyState.value = StudySessionUiState()
    }

    // --- Card & Deck Controls ---
    fun updateCard(
        card: FlashcardEntity,
        importance: ImportanceLevel = card.importance,
        notes: String = card.personalNotes,
        targetDateEpochDay: Long? = card.targetDateEpochDay,
        isSuspended: Boolean = card.isSuspended,
        isBookmarked: Boolean = card.isBookmarked,
        isFormula: Boolean = card.isFormula,
        ocrReportedIncorrect: Boolean = card.ocrReportedIncorrect
    ) = viewModelScope.launch {
        val updated = repository.updateCardDetails(
            card, importance, notes, targetDateEpochDay, isSuspended, isBookmarked, isFormula, ocrReportedIncorrect
        )
        syncCardInActiveStudy(updated)
    }

    fun attachTag(cardId: Long, tagName: String, colorHex: Long = 0xFF7657F6) = viewModelScope.launch {
        repository.createOrAttachTag(cardId, tagName, colorHex)
        refreshCurrentCardTags(cardId)
    }

    fun detachTag(cardId: Long, tagId: Long) = viewModelScope.launch {
        repository.detachTag(cardId, tagId)
        refreshCurrentCardTags(cardId)
    }

    private suspend fun refreshCurrentCardTags(cardId: Long) {
        if (_studyState.value.currentItem?.card?.id == cardId) {
            val tags = repository.db.flashcardDao().getCardWithTagsById(cardId)?.tags.orEmpty()
            _studyState.update { it.copy(currentCardTags = tags) }
        }
    }

    private fun syncCardInActiveStudy(updated: FlashcardEntity) {
        _studyState.update { state ->
            if (!state.isActive) return@update state
            val newQueue = state.queue.map { item ->
                if (item.card.id == updated.id) item.copy(card = updated) else item
            }
            state.copy(queue = newQueue)
        }
    }

    fun cropDiagramIntoCard(
        sourceCard: FlashcardEntity,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float,
        note: String
    ) = viewModelScope.launch {
        val created = pdfEngine.createCroppedImageCard(sourceCard, left, top, right, bottom, note)
        if (created != null) {
            _statusBanner.value = "Cropped diagram saved as an Image Flashcard!"
            refreshStorageStats()
        } else {
            _statusBanner.value = "Could not crop image from this page."
        }
    }

    fun updateDeck(deck: DeckEntity) = viewModelScope.launch {
        repository.updateDeck(deck)
    }

    fun deleteDeck(deckId: Long) = viewModelScope.launch {
        repository.deleteDeckWithFiles(deckId)
        refreshStorageStats()
    }

    fun deleteCards(cardIds: List<Long>) = viewModelScope.launch {
        if (cardIds.isEmpty()) return@launch
        repository.deleteCardsFromDeck(cardIds)
        refreshStorageStats()
        _statusBanner.value = "Deleted ${cardIds.size} card(s) from deck."
    }

    fun createTag(name: String, colorHex: Long) = viewModelScope.launch {
        if (name.isBlank()) return@launch
        repository.db.tagDao().insertTag(TagEntity(name = name.trim(), colorHex = colorHex))
    }

    fun deleteTag(tag: TagEntity) = viewModelScope.launch {
        repository.db.tagDao().deleteTag(tag)
    }

    fun postponeCardToday(cardId: Long) = viewModelScope.launch {
        repository.postponeCardToday(cardId)
        _statusBanner.value = "Card postponed until tomorrow."
    }

    suspend fun searchEverything(query: String): List<FlashcardWithTags> {
        val q = query.trim()
        if (q.isBlank()) return emptyList()
        return repository.db.flashcardDao().searchCards(q)
    }

    // --- Focus Timer ---
    fun selectFocusPreset(minutes: Int, label: String) {
        timerJob?.cancel()
        val secs = minutes.coerceIn(1, 180) * 60
        _focusTimer.value = FocusTimerUiState(totalSeconds = secs, remainingSeconds = secs, isRunning = false, label = label)
    }

    fun toggleFocusTimer() {
        val cur = _focusTimer.value
        if (cur.isRunning) {
            timerJob?.cancel()
            _focusTimer.update { it.copy(isRunning = false) }
        } else {
            _focusTimer.update { it.copy(isRunning = true) }
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_focusTimer.value.remainingSeconds > 0 && _focusTimer.value.isRunning) {
                    delay(1000L)
                    _focusTimer.update {
                        val next = (it.remainingSeconds - 1).coerceAtLeast(0)
                        it.copy(remainingSeconds = next, isRunning = next > 0)
                    }
                }
                if (_focusTimer.value.remainingSeconds == 0) {
                    _statusBanner.value = "${_focusTimer.value.label} completed!"
                }
            }
        }
    }

    fun resetFocusTimer() {
        timerJob?.cancel()
        _focusTimer.update { it.copy(remainingSeconds = it.totalSeconds, isRunning = false) }
    }

    // --- Backup, Restore, Export, Storage ---
    fun refreshStorageStats() = viewModelScope.launch {
        _storageStats.value = repository.computeStorageStats()
    }

    fun clearRenderCache() = viewModelScope.launch {
        repository.clearRenderCache()
        refreshStorageStats()
        _statusBanner.value = "Render cache cleared."
    }

    fun exportBackupZip(uri: Uri) = viewModelScope.launch {
        backupManager.exportFullBackupZip(uri)
            .onSuccess { count -> _statusBanner.value = "Full backup exported ($count cards + PDFs & images)." }
            .onFailure { _statusBanner.value = "Backup failed: ${it.localizedMessage}" }
    }

    fun restoreBackupZip(uri: Uri) = viewModelScope.launch {
        backupManager.restoreFullBackupZip(uri)
            .onSuccess { count ->
                refreshStorageStats()
                _statusBanner.value = "Backup restored ($count flashcards)."
            }
            .onFailure { _statusBanner.value = "Restore failed: ${it.localizedMessage}" }
    }

    fun exportCsv(uri: Uri, deckId: Long? = null) = viewModelScope.launch {
        backupManager.exportCardsCsv(uri, deckId)
            .onSuccess { count -> _statusBanner.value = "Exported $count cards to CSV." }
            .onFailure { _statusBanner.value = "CSV export failed: ${it.localizedMessage}" }
    }

    fun exportHistoryJson(uri: Uri) = viewModelScope.launch {
        backupManager.exportStudyHistoryJson(uri)
            .onSuccess { count -> _statusBanner.value = "Exported study history ($count review records) to JSON." }
            .onFailure { _statusBanner.value = "JSON export failed: ${it.localizedMessage}" }
    }

    // --- Helpers ---
    private fun computeStreakSync(reviews: List<ReviewHistoryEntity>): StreakInfo {
        if (reviews.isEmpty()) return StreakInfo(0, 0, 0, emptyMap())
        val zone = ZoneId.systemDefault()
        val activity = mutableMapOf<Long, Int>()
        for (r in reviews) {
            val day = Instant.ofEpochMilli(r.reviewedAt).atZone(zone).toLocalDate().toEpochDay()
            activity[day] = (activity[day] ?: 0) + 1
        }
        val sorted = activity.keys.sorted()
        var longest = 1
        var run = 1
        for (i in 1 until sorted.size) {
            if (sorted[i] == sorted[i - 1] + 1L) {
                run++
                if (run > longest) longest = run
            } else {
                run = 1
            }
        }
        val today = LocalDate.now(zone).toEpochDay()
        var current = 0
        var cursor = if (activity.containsKey(today)) today else today - 1L
        while (activity.containsKey(cursor)) {
            current++
            cursor--
        }
        return StreakInfo(current, longest, activity.size, activity)
    }

    private fun buildRecommendations(
        decks: List<DeckEntity>,
        cards: List<FlashcardEntity>,
        reports: List<DeckDeadlineReport>,
        priority: PriorityCounts
    ): List<String> {
        val list = mutableListOf<String>()
        reports.firstOrNull { it.status == DeadlineStatus.AT_RISK }?.let { r ->
            list += "${r.deckName}: ${r.warningMessage ?: "Needs ${r.requiredNewCardsPerDay} new cards/day to meet deadline."}"
        }
        reports.maxByOrNull { it.overdueCards }?.takeIf { it.overdueCards > 0 }?.let { r ->
            list += "Your ${r.deckName} deck has ${r.overdueCards} overdue cards waiting."
        }
        val byDeckForgotten = cards.filter { it.forgottenCount >= 2 }.groupBy { it.deckId }
        val topForgottenDeck = byDeckForgotten.maxByOrNull { it.value.size }
        if (topForgottenDeck != null && topForgottenDeck.value.isNotEmpty()) {
            val dName = decks.firstOrNull { it.id == topForgottenDeck.key }?.name ?: "your deck"
            list += "You are forgetting ${topForgottenDeck.value.size} cards in $dName — try Difficult Revision."
        }
        if (priority.important > 0) {
            list += "${priority.important} Important/Critical cards are marked for high-priority mastery."
        }
        if (list.isEmpty() && cards.isNotEmpty()) {
            list += "You're caught up! Keep your streak alive with a quick formula or random revision."
        }
        return list.take(3)
    }

    private fun pickMotivationalMessage(
        memorized: Int,
        total: Int,
        today: TodayTargetSummary,
        streak: Int
    ): String {
        val messages = when {
            total == 0 -> listOf("Import your first PDF to turn every page into lasting knowledge.")
            today.completionPercent >= 100f -> listOf(
                "Target crushed! Today's revision goal is 100% complete.",
                "Outstanding discipline — every scheduled card for today is done!"
            )
            streak >= 7 -> listOf(
                "$streak-day streak! Consistency beats cramming every single time.",
                "Momentum is on your side — $memorized of $total cards already studied!"
            )
            memorized > 0 -> listOf(
                "Every card you revise takes you one step closer to mastery.",
                "You've studied $memorized of $total cards. ${today.remainingToday} left for today's goal!"
            )
            else -> listOf(
                "Your flashcards are ready. Start with just 5 cards to build momentum!",
                "Turn every page into permanent memory, one spaced review at a time."
            )
        }
        val daySeed = LocalDate.now().dayOfYear
        return messages[daySeed % messages.size]
    }
}
