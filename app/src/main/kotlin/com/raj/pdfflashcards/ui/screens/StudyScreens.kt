package com.raj.pdfflashcards.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Crop
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.data.pdf.PdfPageRenderCache
import com.raj.pdfflashcards.data.preferences.AppPreferences
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.ui.FocusTimerUiState
import com.raj.pdfflashcards.ui.StudySessionUiState
import com.raj.pdfflashcards.ui.components.GradientHeroCard
import com.raj.pdfflashcards.ui.components.ImportanceBadge
import com.raj.pdfflashcards.ui.components.PillBadge
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.StatusBadge
import com.raj.pdfflashcards.ui.components.TagChip
import com.raj.pdfflashcards.ui.components.TargetDatePickerModal
import com.raj.pdfflashcards.ui.components.formatDurationMinutes
import com.raj.pdfflashcards.ui.components.formatEpochDay
import com.raj.pdfflashcards.ui.theme.BrandColors
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyHubScreen(
    decks: List<DeckEntity>,
    tags: List<TagEntity>,
    focusTimer: FocusTimerUiState,
    onSelectFocusPreset: (Int, String) -> Unit,
    onToggleFocusTimer: () -> Unit,
    onResetFocusTimer: () -> Unit,
    onStartStudyMode: (StudyMode, Long?, Long?) -> Unit
) {
    var selectedDeckId by remember { mutableStateOf<Long?>(null) }
    var selectedTagId by remember { mutableStateOf<Long?>(tags.firstOrNull()?.id) }
    var showCustomTimer by remember { mutableStateOf(false) }

    if (showCustomTimer) {
        var mins by remember { mutableStateOf("40") }
        AlertDialog(
            onDismissRequest = { showCustomTimer = false },
            title = { Text("Custom Focus Timer") },
            text = {
                OutlinedTextField(
                    value = mins,
                    onValueChange = { mins = it.filter(Char::isDigit) },
                    label = { Text("Minutes") },
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSelectFocusPreset(mins.toIntOrNull()?.coerceIn(1, 180) ?: 25, "Custom Focus")
                    showCustomTimer = false
                }) { Text("Set Timer") }
            },
            dismissButton = { TextButton(onClick = { showCustomTimer = false }) { Text("Cancel") } }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Study Center", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Text(
                "Choose a study mode or start today's prioritized spaced-repetition session.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Focus Timer Card
        item {
            GradientHeroCard(colors = listOf(BrandColors.Purple, BrandColors.Pink)) {
                val mins = focusTimer.remainingSeconds / 60
                val secs = focusTimer.remainingSeconds % 60
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Timer, null, tint = Color.White, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(focusTimer.label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        }
                        Text(
                            "%02d:%02d".format(mins, secs),
                            style = MaterialTheme.typography.displaySmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Row {
                        IconButton(
                            onClick = onToggleFocusTimer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.22f))
                        ) {
                            Icon(
                                if (focusTimer.isRunning) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = "Toggle timer",
                                tint = Color.White
                            )
                        }
                        Spacer(Modifier.width(8.dp))
                        IconButton(
                            onClick = onResetFocusTimer,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f))
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer", tint = Color.White)
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        Triple(25, "Pomodoro", "25m"),
                        Triple(5, "Short Break", "5m"),
                        Triple(15, "Long Break", "15m")
                    ).forEach { (m, lbl, short) ->
                        Surface(
                            color = Color.White.copy(alpha = 0.20f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.clickable { onSelectFocusPreset(m, lbl) }
                        ) {
                            Text(short, color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
                        }
                    }
                    Surface(
                        color = Color.White.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable { showCustomTimer = true }
                    ) {
                        Text("Custom", color = Color.White, modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Deck Scope Filter
        item {
            Text("Filter by Deck", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedDeckId == null,
                        onClick = { selectedDeckId = null },
                        label = { Text("All Active Decks") }
                    )
                }
                items(decks.filter { !it.isArchived }) { deck ->
                    FilterChip(
                        selected = selectedDeckId == deck.id,
                        onClick = { selectedDeckId = deck.id },
                        label = { Text(deck.name) }
                    )
                }
            }
        }

        // Tag selector for Custom Tag Revision
        if (tags.isNotEmpty()) {
            item {
                Text("Custom Tag Filter", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tags) { tag ->
                        FilterChip(
                            selected = selectedTagId == tag.id,
                            onClick = { selectedTagId = tag.id },
                            label = { Text(tag.name) }
                        )
                    }
                }
            }
        }

        // 10 Study Modes
        item {
            Text("10 Study Modes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        val modeColors = listOf(
            BrandColors.Purple, BrandColors.Pink, BrandColors.Red, BrandColors.Orange, BrandColors.Cyan,
            BrandColors.Blue, BrandColors.Purple, BrandColors.Green, BrandColors.Orange, BrandColors.Blue
        )
        items(StudyMode.entries.withIndex().toList(), key = { it.value.name }) { (index, mode) ->
            val color = modeColors[index % modeColors.size]
            SectionCard(onClick = {
                onStartStudyMode(mode, selectedDeckId, if (mode == StudyMode.CUSTOM_TAG_REVISION) selectedTagId else null)
            }) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(color.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "${index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = color
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(mode.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(mode.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Start", tint = color)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ActiveStudySessionScreen(
    state: StudySessionUiState,
    preferences: AppPreferences,
    documentsById: Map<Long, PdfDocumentEntity>,
    allTags: List<TagEntity>,
    focusTimer: FocusTimerUiState,
    onToggleFocusTimer: () -> Unit,
    onToggleReveal: () -> Unit,
    onRateCard: (ReviewRating) -> Unit,
    onScheduleExtraRepeats: (Int) -> Unit,
    onUndo: () -> Unit,
    onExitSession: () -> Unit,
    onDismissSummary: () -> Unit,
    onUpdateCard: (
        card: FlashcardEntity,
        importance: ImportanceLevel,
        notes: String,
        targetEpoch: Long?,
        suspended: Boolean,
        bookmarked: Boolean,
        formula: Boolean,
        ocrIncorrect: Boolean
    ) -> Unit,
    onAttachTag: (Long, String) -> Unit,
    onDetachTag: (Long, Long) -> Unit,
    onCropDiagram: (FlashcardEntity, Float, Float, Float, Float, String) -> Unit
) {
    val haptics = LocalHapticFeedback.current

    // Session Summary Screen
    val summary = state.completedSummary
    if (summary != null) {
        Scaffold(
            topBar = { TopAppBar(title = { Text("Session Complete!") }) }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(BrandColors.Green.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CheckCircle, null, tint = BrandColors.Green, modifier = Modifier.size(54.dp))
                }
                Spacer(Modifier.height(12.dp))
                Text("Awesome Study Session!", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.height(16.dp))
                SectionCard {
                    SessionSummaryRow("Cards reviewed", "${summary.cardsReviewed}")
                    SessionSummaryRow("New cards learned", "${summary.newCards}")
                    SessionSummaryRow("Remembered (Good/Easy)", "${summary.remembered}", BrandColors.Green)
                    SessionSummaryRow("Hard", "${summary.hard}", BrandColors.Orange)
                    SessionSummaryRow("Forgotten (Again)", "${summary.forgotten}", BrandColors.Red)
                    SessionSummaryRow("Extra repetitions", "${summary.extraRepetitions}", BrandColors.Purple)
                    SessionSummaryRow("Time spent", formatDurationMinutes(summary.durationMs))
                    SessionSummaryRow("Accuracy", "${summary.accuracyPercent.roundToInt()}%", BrandColors.Cyan)
                    SessionSummaryRow("Next study", summary.nextDueDescription)
                    SessionSummaryRow("Daily target completion", "${summary.dailyTargetPercent.roundToInt()}%", BrandColors.Blue)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    onClick = onDismissSummary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                ) {
                    Text("DONE", fontWeight = FontWeight.ExtraBold)
                }
            }
        }
        return
    }

    val item = state.currentItem ?: return
    val card = item.card
    val doc = card.sourceDocumentId?.let { documentsById[it] }

    var showRepeatDialog by remember { mutableStateOf(false) }
    var showControlsSheet by remember { mutableStateOf(false) }
    var showFullscreen by remember { mutableStateOf(false) }
    var showOriginalPdf by remember { mutableStateOf(false) }
    var showCropModal by remember { mutableStateOf(false) }

    // Load high-resolution bitmap on demand for PDF pages (never cropped!), or image file directly
    var displayBitmap by remember(card.id) { mutableStateOf<Bitmap?>(null) }
    var loadingBitmap by remember(card.id) { mutableStateOf(true) }
    LaunchedEffect(card.id, doc?.filePath) {
        loadingBitmap = true
        displayBitmap = if (card.cardType == CardType.PDF_PAGE && doc != null) {
            PdfPageRenderCache.renderHighResPage(doc.filePath, card.sourcePageNumber, 1600)
                ?: BitmapFactory.decodeFile(card.imageFilePath)
        } else {
            BitmapFactory.decodeFile(card.imageFilePath)
        }
        loadingBitmap = false
    }

    if (showOriginalPdf && doc != null) {
        Dialog(
            onDismissRequest = { showOriginalPdf = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            OriginalPdfViewerModal(
                document = doc,
                initialPage = card.sourcePageNumber,
                onDismiss = { showOriginalPdf = false }
            )
        }
    }

    if (showCropModal) {
        CropDiagramModal(
            sourceCard = card,
            pdfPath = doc?.filePath,
            onDismiss = { showCropModal = false },
            onConfirmCrop = { l, t, r, b, note ->
                showCropModal = false
                onCropDiagram(card, l, t, r, b, note)
            }
        )
    }

    if (showFullscreen && displayBitmap != null) {
        FullscreenCardModal(
            bitmap = displayBitmap!!,
            title = "${card.sourceDocumentName} • Page ${card.sourcePageNumber}",
            onDismiss = { showFullscreen = false }
        )
    }

    if (showRepeatDialog) {
        var customCount by remember { mutableStateOf("${preferences.defaultRepeatCount}") }
        AlertDialog(
            onDismissRequest = { showRepeatDialog = false },
            icon = { Icon(Icons.Rounded.Repeat, null, tint = BrandColors.Purple) },
            title = { Text("Repeat Control") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("How many more times should I revise this card in this session? (Max ${preferences.maxExtraRepetitions})")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1, 2, 3, 5).forEach { n ->
                            Button(
                                onClick = {
                                    onScheduleExtraRepeats(n)
                                    showRepeatDialog = false
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                            ) {
                                Text("$n more")
                            }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = customCount,
                            onValueChange = { customCount = it.filter(Char::isDigit) },
                            label = { Text("Custom number") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Button(onClick = {
                            val n = customCount.toIntOrNull() ?: 1
                            onScheduleExtraRepeats(n)
                            showRepeatDialog = false
                        }) { Text("Schedule") }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = { showRepeatDialog = false }) { Text("Close") } }
        )
    }

    if (showControlsSheet) {
        CardControlsBottomSheet(
            card = card,
            tags = state.currentCardTags,
            allTags = allTags,
            hasOriginalPdf = doc != null,
            datePattern = preferences.dateFormatPattern,
            onDismiss = { showControlsSheet = false },
            onUpdateCard = onUpdateCard,
            onAttachTag = onAttachTag,
            onDetachTag = onDetachTag,
            onOpenOriginalPdf = {
                showControlsSheet = false
                showOriginalPdf = true
            },
            onOpenCropModal = {
                showControlsSheet = false
                showCropModal = true
            }
        )
    }

    var dragOffset by remember(card.id, state.currentIndex) { mutableStateOf(Offset.Zero) }
    var zoomScale by remember(card.id, state.currentIndex) { mutableFloatStateOf(1f) }
    var panOffset by remember(card.id, state.currentIndex) { mutableStateOf(Offset.Zero) }

    val pendingSwipeRating: ReviewRating? = remember(dragOffset, preferences) {
        val threshold = 135f
        when {
            abs(dragOffset.x) > abs(dragOffset.y) && dragOffset.x < -threshold -> preferences.swipeLeftAction
            abs(dragOffset.x) > abs(dragOffset.y) && dragOffset.x > threshold -> preferences.swipeRightAction
            abs(dragOffset.y) > abs(dragOffset.x) && dragOffset.y < -threshold -> preferences.swipeUpAction
            abs(dragOffset.y) > abs(dragOffset.x) && dragOffset.y > threshold -> preferences.swipeDownAction
            else -> null
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Card ${state.currentIndex + 1} / ${state.queue.size}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            if (item.isExtraRep) {
                                Spacer(Modifier.width(6.dp))
                                PillBadge("EXTRA REP", BrandColors.Purple)
                            }
                        }
                        Text(
                            "${card.sourceDocumentName} • p.${card.sourcePageNumber}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onExitSession) { Icon(Icons.Rounded.Close, "End Session") }
                },
                actions = {
                    // Mini Focus Timer pill
                    val fm = focusTimer.remainingSeconds / 60
                    val fs = focusTimer.remainingSeconds % 60
                    Surface(
                        color = BrandColors.Purple.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.clickable { onToggleFocusTimer() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.Timer, null, tint = BrandColors.Purple, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("%02d:%02d".format(fm, fs), style = MaterialTheme.typography.labelSmall, color = BrandColors.Purple, fontWeight = FontWeight.Bold)
                        }
                    }
                    IconButton(enabled = state.undoStack.isNotEmpty(), onClick = onUndo) {
                        Icon(Icons.AutoMirrored.Rounded.Undo, "Undo")
                    }
                    IconButton(onClick = { showControlsSheet = true }) {
                        Icon(Icons.Rounded.Tune, "Card Controls")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(horizontal = 12.dp, vertical = 6.dp)
        ) {
            LinearProgressIndicator(
                progress = { ((state.currentIndex + 1).toFloat() / state.queue.size.coerceAtLeast(1)).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp)),
                color = BrandColors.Purple,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Round
            )

            Spacer(Modifier.height(6.dp))

            // Metadata & Badges row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item { PillBadge(card.cardType.label, BrandColors.Blue) }
                item { StatusBadge(card.memorizationStatus) }
                item { ImportanceBadge(card.importance) }
                if (card.targetDateEpochDay != null) {
                    item { PillBadge("Due ${formatEpochDay(card.targetDateEpochDay, preferences.dateFormatPattern)}", BrandColors.Orange) }
                }
                items(state.currentCardTags) { TagChip(it) }
            }

            if (state.lastScheduledExtraMsg != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    state.lastScheduledExtraMsg,
                    style = MaterialTheme.typography.labelSmall,
                    color = BrandColors.Green,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.height(6.dp))

            // Primary Flashcard Content (Aspect ratio preserved, pinch-to-zoom, swipe-to-rate when zoom==1f!)
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .offset {
                        if (preferences.cardAnimationsEnabled && !preferences.reducedAnimations) {
                            IntOffset(dragOffset.x.roundToInt(), dragOffset.y.roundToInt())
                        } else {
                            IntOffset.Zero
                        }
                    }
                    .pointerInput(card.id, state.currentIndex, zoomScale) {
                        if (zoomScale <= 1.05f) {
                            detectDragGestures(
                                onDragEnd = {
                                    val chosen = pendingSwipeRating
                                    dragOffset = Offset.Zero
                                    if (chosen != null) {
                                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                        onRateCard(chosen)
                                    }
                                },
                                onDragCancel = { dragOffset = Offset.Zero },
                                onDrag = { _, dragAmount ->
                                    dragOffset += dragAmount
                                }
                            )
                        }
                    },
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 6.dp,
                color = MaterialTheme.colorScheme.surface
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 300.dp, max = 560.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White)
                                .pointerInput(card.id) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextZoom = (zoomScale * zoom).coerceIn(1f, 4f)
                                        zoomScale = nextZoom
                                        panOffset = if (nextZoom > 1f) panOffset + pan else Offset.Zero
                                    }
                                }
                                .pointerInput(card.id) {
                                    detectTapGestures(
                                        onTap = { onToggleReveal() },
                                        onDoubleTap = {
                                            zoomScale = if (zoomScale > 1.2f) 1f else 2.2f
                                            if (zoomScale == 1f) panOffset = Offset.Zero
                                        }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (loadingBitmap) {
                                CircularProgressIndicator()
                            } else if (displayBitmap != null) {
                                Image(
                                    bitmap = displayBitmap!!.asImageBitmap(),
                                    contentDescription = "Flashcard page ${card.sourcePageNumber}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer(
                                            scaleX = zoomScale,
                                            scaleY = zoomScale,
                                            translationX = panOffset.x,
                                            translationY = panOffset.y
                                        )
                                )
                            } else {
                                Text("Image unavailable", color = Color.DarkGray)
                            }

                            // Floating action icons on card corner
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                SmallOverlayIcon(
                                    icon = if (card.isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    tint = BrandColors.Orange,
                                    onClick = {
                                        onUpdateCard(
                                            card, card.importance, card.personalNotes,
                                            card.targetDateEpochDay, card.isSuspended,
                                            !card.isBookmarked, card.isFormula, card.ocrReportedIncorrect
                                        )
                                    }
                                )
                                SmallOverlayIcon(
                                    icon = Icons.Rounded.Fullscreen,
                                    tint = BrandColors.Purple,
                                    onClick = { showFullscreen = true }
                                )
                                if (doc != null) {
                                    SmallOverlayIcon(
                                        icon = Icons.Rounded.Crop,
                                        tint = BrandColors.Cyan,
                                        onClick = { showCropModal = true }
                                    )
                                }
                            }
                        }

                        // Reveal / Flip Details Panel
                        AnimatedVisibility(visible = state.isRevealed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HorizontalDivider()
                                if (card.personalNotes.isNotBlank()) {
                                    Surface(
                                        color = BrandColors.Yellow.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                            Text("Personal Notes", style = MaterialTheme.typography.labelLarge, color = BrandColors.Orange, fontWeight = FontWeight.Bold)
                                            Text(card.personalNotes, style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                                if (card.extractedText.isNotBlank()) {
                                    Surface(
                                        color = BrandColors.Blue.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                            PillBadge("Extracted PDF Text", BrandColors.Blue)
                                            Spacer(Modifier.height(4.dp))
                                            Text(card.extractedText.take(1200), style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                                if (card.ocrText.isNotBlank()) {
                                    Surface(
                                        color = BrandColors.Cyan.copy(alpha = 0.10f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                PillBadge(
                                                    if (card.ocrReportedIncorrect) "OCR Text (Flagged Incorrect)" else "OCR Generated Text",
                                                    if (card.ocrReportedIncorrect) BrandColors.Red else BrandColors.Cyan
                                                )
                                                TextButton(onClick = {
                                                    onUpdateCard(
                                                        card, card.importance, card.personalNotes,
                                                        card.targetDateEpochDay, card.isSuspended,
                                                        card.isBookmarked, card.isFormula, !card.ocrReportedIncorrect
                                                    )
                                                }) {
                                                    Text(if (card.ocrReportedIncorrect) "Unflag" else "Report OCR")
                                                }
                                            }
                                            Text(card.ocrText.take(1200), style = MaterialTheme.typography.bodyMedium)
                                        }
                                    }
                                }
                                Text(
                                    "Reviews: ${card.reviewCount} • Forgotten: ${card.forgottenCount} • Difficulty: ${"%.1f".format(card.difficulty)}/10",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Swipe Action Overlay Pill
                    if (pendingSwipeRating != null) {
                        val swipeColor = ratingColor(pendingSwipeRating)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp),
                            color = swipeColor,
                            shape = RoundedCornerShape(18.dp),
                            shadowElevation = 10.dp
                        ) {
                            Text(
                                pendingSwipeRating.label.uppercase(),
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Quick utility bar: Flip/Details, Repeat Control, Original PDF, Mark Important
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = onToggleReveal,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Flip, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (state.isRevealed) "Hide" else "Details", maxLines = 1)
                }
                OutlinedButton(
                    onClick = { showRepeatDialog = true },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Rounded.Repeat, null, tint = BrandColors.Purple, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Repeat +", maxLines = 1)
                }
                if (doc != null) {
                    OutlinedButton(
                        onClick = { showOriginalPdf = true },
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, tint = BrandColors.Blue, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                }
                IconButton(onClick = {
                    val nextImp = if (card.importance.level >= ImportanceLevel.IMPORTANT.level) {
                        ImportanceLevel.NORMAL
                    } else {
                        ImportanceLevel.CRITICAL
                    }
                    onUpdateCard(
                        card, nextImp, card.personalNotes, card.targetDateEpochDay,
                        card.isSuspended, card.isBookmarked, card.isFormula, card.ocrReportedIncorrect
                    )
                }) {
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = "Mark Important",
                        tint = if (card.importance.level >= ImportanceLevel.IMPORTANT.level) BrandColors.Pink else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            // 4 Rating Action Buttons (ALWAYS visible + haptic feedback)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ReviewRating.entries.forEach { rating ->
                    val intervalLabel = state.intervalPreviews[rating] ?: ""
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onRateCard(rating)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(54.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(4.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ratingColor(rating))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(rating.label.uppercase(), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold)
                            Text(intervalLabel, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.9f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmallOverlayIcon(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .clickable { onClick() },
        color = Color.White.copy(alpha = 0.92f),
        shadowElevation = 3.dp,
        shape = CircleShape
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun FullscreenCardModal(
    bitmap: Bitmap,
    title: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val next = (scale * zoom).coerceIn(1f, 5f)
                        scale = next
                        offset = if (next > 1f) offset + pan else Offset.Zero
                    }
                }
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(scaleX = scale, scaleY = scale, translationX = offset.x, translationY = offset.y)
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.6f))
            ) {
                Icon(Icons.Rounded.Close, "Close Fullscreen", tint = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CardControlsBottomSheet(
    card: FlashcardEntity,
    tags: List<TagEntity>,
    allTags: List<TagEntity>,
    hasOriginalPdf: Boolean,
    datePattern: String,
    onDismiss: () -> Unit,
    onUpdateCard: (FlashcardEntity, ImportanceLevel, String, Long?, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onAttachTag: (Long, String) -> Unit,
    onDetachTag: (Long, Long) -> Unit,
    onOpenOriginalPdf: () -> Unit,
    onOpenCropModal: () -> Unit
) {
    var notes by remember(card.id) { mutableStateOf(card.personalNotes) }
    var importance by remember(card.id) { mutableStateOf(card.importance) }
    var targetEpoch by remember(card.id) { mutableStateOf(card.targetDateEpochDay) }
    var suspended by remember(card.id) { mutableStateOf(card.isSuspended) }
    var bookmarked by remember(card.id) { mutableStateOf(card.isBookmarked) }
    var isFormula by remember(card.id) { mutableStateOf(card.isFormula) }
    var ocrBad by remember(card.id) { mutableStateOf(card.ocrReportedIncorrect) }
    var newTagName by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        TargetDatePickerModal(
            initialEpochDay = targetEpoch,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                targetEpoch = it
                showDatePicker = false
            }
        )
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Card Controls & Notes", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Personal Notes") },
                minLines = 2,
                modifier = Modifier.fillMaxWidth()
            )

            Text("Importance Level", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ImportanceLevel.entries.forEach { lvl ->
                    FilterChip(selected = importance == lvl, onClick = { importance = lvl }, label = { Text(lvl.label) })
                }
            }

            Text("Tags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = newTagName,
                    onValueChange = { newTagName = it },
                    label = { Text("Add tag") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    if (newTagName.isNotBlank()) {
                        onAttachTag(card.id, newTagName.trim())
                        newTagName = ""
                    }
                }) { Icon(Icons.Rounded.Add, "Attach Tag") }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                tags.forEach { t ->
                    FilterChip(selected = true, onClick = { onDetachTag(card.id, t.id) }, label = { Text("${t.name} ×") })
                }
                allTags.filter { at -> tags.none { it.id == at.id } }.take(6).forEach { avail ->
                    FilterChip(selected = false, onClick = { onAttachTag(card.id, avail.name) }, label = { Text("+ ${avail.name}") })
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = isFormula, onClick = { isFormula = !isFormula }, label = { Text("Formula Card") }, leadingIcon = { Icon(Icons.Rounded.Functions, null, Modifier.size(16.dp)) })
                FilterChip(selected = bookmarked, onClick = { bookmarked = !bookmarked }, label = { Text("Bookmarked") }, leadingIcon = { Icon(Icons.Rounded.Bookmark, null, Modifier.size(16.dp)) })
                FilterChip(selected = suspended, onClick = { suspended = !suspended }, label = { Text("Suspend Card") })
                if (card.isOcrGenerated) {
                    FilterChip(selected = ocrBad, onClick = { ocrBad = !ocrBad }, label = { Text("Report OCR Error") })
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { showDatePicker = true }, modifier = Modifier.weight(1f)) {
                    Text("Date: ${formatEpochDay(targetEpoch, datePattern)}", maxLines = 1)
                }
                if (hasOriginalPdf) {
                    OutlinedButton(onClick = onOpenOriginalPdf, modifier = Modifier.weight(1f)) {
                        Text("Original PDF")
                    }
                }
                OutlinedButton(onClick = onOpenCropModal, modifier = Modifier.weight(1f)) {
                    Text("Crop Image")
                }
            }

            Button(
                onClick = {
                    onUpdateCard(card, importance, notes, targetEpoch, suspended, bookmarked, isFormula, ocrBad)
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Card Changes")
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

private fun ratingColor(rating: ReviewRating): Color = when (rating) {
    ReviewRating.AGAIN -> BrandColors.Red
    ReviewRating.HARD -> BrandColors.Orange
    ReviewRating.GOOD -> BrandColors.Green
    ReviewRating.EASY -> BrandColors.Blue
}

@Composable
private fun SessionSummaryRow(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
    }
}
