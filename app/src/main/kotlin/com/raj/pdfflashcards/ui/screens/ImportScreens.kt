package com.raj.pdfflashcards.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.domain.model.DuplicateAction
import com.raj.pdfflashcards.domain.model.ImportConfig
import com.raj.pdfflashcards.domain.model.ImportPhase
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.ui.ImportUiState
import com.raj.pdfflashcards.ui.components.GradientHeroCard
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.TargetDatePickerModal
import com.raj.pdfflashcards.ui.components.formatBytes
import com.raj.pdfflashcards.ui.components.formatEpochDay
import com.raj.pdfflashcards.ui.theme.BrandColors
import java.time.LocalDate
import kotlin.math.ceil

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ImportFlowScreen(
    state: ImportUiState,
    existingDecks: List<DeckEntity>,
    dateFormatPattern: String,
    onResolveDuplicate: (DuplicateAction) -> Unit,
    onStartPdfImport: (ImportConfig) -> Unit,
    onStartImageImport: (ImportConfig) -> Unit,
    onCancelImport: () -> Unit,
    onStartStudyingDeck: (Long) -> Unit,
    onClose: () -> Unit
) {
    // 1. Completion Screen
    val result = state.lastResult
    if (result != null && !state.isImporting) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("Import Complete") },
                    navigationIcon = {
                        IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = "Close") }
                    }
                )
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(92.dp)
                        .clip(CircleShape)
                        .background(BrandColors.Green.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = BrandColors.Green,
                        modifier = Modifier.size(56.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "IMPORT SUCCESSFUL!",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = BrandColors.Green
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    result.deckName,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(20.dp))
                SectionCard {
                    SummaryStatRow("PDF pages", result.pdfPages.toString())
                    SummaryStatRow("Page flashcards created", result.pageCardsCreated.toString())
                    SummaryStatRow("Images extracted", result.imagesExtracted.toString())
                    SummaryStatRow("Image flashcards created", result.imageCardsCreated.toString())
                    if (result.ocrPagesProcessed > 0) {
                        SummaryStatRow("Scanned pages OCR'd", result.ocrPagesProcessed.toString())
                    }
                    Spacer(Modifier.height(6.dp))
                    SummaryStatRow("Total cards added", result.totalCardsCreated.toString(), highlight = true)
                }
                Spacer(Modifier.height(24.dp))
                Button(
                    onClick = { onStartStudyingDeck(result.deckId) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("START STUDYING", fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClose,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("Back to Library")
                }
            }
        }
        return
    }

    // 2. Processing Screen
    if (state.isImporting) {
        val p = state.progress
        Scaffold(
            topBar = {
                TopAppBar(title = { Text("Processing Document") })
            }
        ) { pad ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                GradientHeroCard(colors = listOf(BrandColors.Purple, BrandColors.Blue)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(34.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                "IMPORTING",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                p.fileName.ifBlank { "Document" },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    LinearProgressIndicator(
                        progress = { p.fraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = BrandColors.Yellow,
                        trackColor = Color.White.copy(alpha = 0.25f),
                        strokeCap = StrokeCap.Round
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        if (p.totalPages > 0) "Processing page ${p.currentPage} of ${p.totalPages}"
                        else p.phase.label,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${p.phase.label} • ${p.extractedImagesCount} images extracted • ${p.ocrPagesCount} OCR pages",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.9f)
                    )
                }

                Spacer(Modifier.height(20.dp))
                SectionCard {
                    val steps = listOf(
                        ImportPhase.PREPARING to "Reading PDF",
                        ImportPhase.DETECTING_PAGES to "Detecting page count",
                        ImportPhase.RENDERING_PAGES to "Rendering pages & creating flashcards",
                        ImportPhase.EXTRACTING_IMAGES to "Extracting embedded images & text",
                        ImportPhase.RUNNING_OCR to "Optional offline OCR on scanned pages",
                        ImportPhase.SAVING to "Saving content to local database"
                    )
                    steps.forEach { (phase, label) ->
                        val active = p.phase == phase
                        val passed = p.phase.ordinal > phase.ordinal
                        Row(
                            modifier = Modifier.padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            when {
                                passed -> Icon(Icons.Rounded.CheckCircle, null, tint = BrandColors.Green, modifier = Modifier.size(18.dp))
                                active -> CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                else -> Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }

                Spacer(Modifier.height(20.dp))
                OutlinedButton(
                    onClick = onCancelImport,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel Import", color = BrandColors.Red)
                }
            }
        }
        return
    }

    // Duplicate Detection Dialog
    val dupDoc = state.currentInspection?.duplicateDocument
    if (state.duplicateActionNeeded && dupDoc != null) {
        AlertDialog(
            onDismissRequest = {},
            icon = { Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = BrandColors.Orange) },
            title = { Text("Duplicate PDF Detected") },
            text = {
                Text("\"${dupDoc.fileName}\" (${dupDoc.pageCount} pages) appears to be already imported. What would you like to do?")
            },
            confirmButton = {
                Button(onClick = { onResolveDuplicate(DuplicateAction.IMPORT_SEPARATE) }) {
                    Text("Import Separate")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onResolveDuplicate(DuplicateAction.SKIP)
                        onClose()
                    }) { Text("Skip") }
                    TextButton(onClick = { onResolveDuplicate(DuplicateAction.REPLACE) }) { Text("Replace") }
                }
            }
        )
    }

    // 3. Inspection / Configuration Screen
    val isImageImport = state.pendingImageUris.isNotEmpty() && state.pendingPdfUris.isEmpty()
    val inspection = state.currentInspection
    val initialPdfName = inspection?.displayName
        ?: if (isImageImport) "${state.pendingImageUris.size} Selected Image(s)" else "Selected Document.pdf"
    val initialDeckName = if (isImageImport) {
        "Image Study Deck"
    } else {
        initialPdfName.removeSuffix(".pdf").removeSuffix(".PDF").replace('_', ' ')
    }

    var deckName by remember(initialDeckName) { mutableStateOf(initialDeckName) }
    var subject by remember { mutableStateOf("") }
    var tagInput by remember { mutableStateOf("") }
    val selectedTags = remember { mutableStateListOf("Exam Prep") }
    var importance by remember { mutableStateOf(ImportanceLevel.IMPORTANT) }
    var targetEpochDay by remember { mutableStateOf<Long?>(LocalDate.now().plusDays(30).toEpochDay()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var dailyLimitText by remember { mutableStateOf("") }
    var dailyMinutesText by remember { mutableStateOf("45") }
    var notifyEnabled by remember { mutableStateOf(true) }
    var runOcr by remember { mutableStateOf(true) }
    var extractImages by remember { mutableStateOf(true) }
    var appendToDeckId by remember(state.preselectedDeckId) { mutableStateOf<Long?>(state.preselectedDeckId) }

    if (showDatePicker) {
        TargetDatePickerModal(
            initialEpochDay = targetEpochDay,
            onDismiss = { showDatePicker = false },
            onDateSelected = {
                targetEpochDay = it
                showDatePicker = false
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (isImageImport) "Configure Image Import" else "Configure PDF Import") },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        if (state.isInspecting) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(Modifier.height(12.dp))
                    Text("Inspecting PDF & detecting page count...")
                }
            }
            return@Scaffold
        }

        if (state.errorMessage != null || state.progress.phase == ImportPhase.FAILED) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                SectionCard {
                    Icon(Icons.Rounded.ErrorOutline, null, tint = BrandColors.Red, modifier = Modifier.size(40.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("Import Error", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(state.errorMessage ?: state.progress.errorMessage ?: "Unknown error")
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onClose) { Text("Close") }
                }
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GradientHeroCard(colors = listOf(BrandColors.Blue, BrandColors.Cyan)) {
                    Text(
                        if (isImageImport) "IMAGES READY"
                        else if (state.pendingPdfUris.size > 1) "${state.pendingPdfUris.size} PDFs SELECTED"
                        else "PDF READY",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                    Text(initialPdfName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = Color.White)
                    if (inspection != null) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${inspection.pageCount} pages • ${formatBytes(inspection.sizeBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
            }

            item {
                SectionCard {
                    OutlinedTextField(
                        value = deckName,
                        onValueChange = { deckName = it },
                        label = { Text("Deck Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { subject = it },
                        label = { Text("Subject (e.g. Mathematics, Anatomy)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (existingDecks.isNotEmpty()) {
                item {
                    SectionCard {
                        Text("Destination Deck", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(6.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = appendToDeckId == null,
                                onClick = { appendToDeckId = null },
                                label = { Text("Create New Deck") }
                            )
                            existingDecks.filter { !it.isArchived }.forEach { d ->
                                FilterChip(
                                    selected = appendToDeckId == d.id,
                                    onClick = { appendToDeckId = d.id },
                                    label = { Text("Add to ${d.name}") }
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionCard {
                    Text("Importance Level", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ImportanceLevel.entries.forEach { lvl ->
                            FilterChip(
                                selected = importance == lvl,
                                onClick = { importance = lvl },
                                label = { Text(lvl.label) }
                            )
                        }
                    }
                }
            }

            item {
                SectionCard {
                    Text("Target Memorization Date", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    val daysLeft = targetEpochDay?.let { (it - LocalDate.now().toEpochDay()).coerceAtLeast(1L) }
                    val autoDaily = if (inspection != null && daysLeft != null) {
                        ceil(inspection.pageCount / daysLeft.toDouble()).toInt()
                    } else null

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showDatePicker = true }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                formatEpochDay(targetEpochDay, dateFormatPattern),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (autoDaily != null && daysLeft != null) {
                                Text(
                                    "Auto daily new cards: ~$autoDaily/day ($daysLeft days)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandColors.Purple
                                )
                            }
                        }
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = "Pick date", tint = BrandColors.Purple)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = dailyLimitText,
                            onValueChange = { dailyLimitText = it.filter(Char::isDigit) },
                            label = { Text("Daily new limit (auto if blank)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dailyMinutesText,
                            onValueChange = { dailyMinutesText = it.filter(Char::isDigit) },
                            label = { Text("Daily min target") },
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                }
            }

            item {
                SectionCard {
                    Text("Tags", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = tagInput,
                            onValueChange = { tagInput = it },
                            label = { Text("Add tag (e.g. GATE, Formula)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = {
                            val clean = tagInput.trim()
                            if (clean.isNotBlank() && clean !in selectedTags) {
                                selectedTags.add(clean)
                                tagInput = ""
                            }
                        }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Add Tag")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        selectedTags.forEach { t ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedTags.remove(t) },
                                label = { Text("$t ×") }
                            )
                        }
                    }
                }
            }

            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Notifications for this deck", fontWeight = FontWeight.SemiBold)
                            Text("Include in daily reminder counts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = notifyEnabled, onCheckedChange = { notifyEnabled = it })
                    }
                    if (!isImageImport) {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Extract embedded images", fontWeight = FontWeight.SemiBold)
                                Text("Create separate image flashcards for diagrams/photos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = extractImages, onCheckedChange = { extractImages = it })
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Offline OCR for scanned pages", fontWeight = FontWeight.SemiBold)
                                Text("Extract searchable text from image-only PDF pages", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(checked = runOcr, onCheckedChange = { runOcr = it })
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val existingDeckName = appendToDeckId?.let { id ->
                            existingDecks.firstOrNull { it.id == id }?.name
                        }
                        val config = ImportConfig(
                            pdfDisplayName = initialPdfName,
                            deckName = existingDeckName ?: deckName.ifBlank { initialDeckName },
                            subject = subject.trim(),
                            tags = selectedTags.toList(),
                            importance = importance,
                            targetDateEpochDay = targetEpochDay,
                            dailyNewLimit = dailyLimitText.toIntOrNull(),
                            dailyMinutesTarget = dailyMinutesText.toIntOrNull(),
                            notificationEnabled = notifyEnabled,
                            runOcrOnScannedPages = runOcr,
                            extractEmbeddedImages = extractImages,
                            existingDeckIdToAppend = appendToDeckId
                        )
                        if (isImageImport) onStartImageImport(config) else onStartPdfImport(config)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                ) {
                    Text("START IMPORTING", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun SummaryStatRow(label: String, value: String, highlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal
        )
        Text(
            value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = if (highlight) BrandColors.Purple else MaterialTheme.colorScheme.onSurface
        )
    }
}
