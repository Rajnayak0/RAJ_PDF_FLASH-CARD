package com.raj.pdfflashcards.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Label
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardWithTags
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.ui.DeckCardSummary
import com.raj.pdfflashcards.ui.components.DeadlineStatusBadge
import com.raj.pdfflashcards.ui.components.ImportanceBadge
import com.raj.pdfflashcards.ui.components.PillBadge
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.StatusBadge
import com.raj.pdfflashcards.ui.components.TagChip
import com.raj.pdfflashcards.ui.components.TargetDatePickerModal
import com.raj.pdfflashcards.ui.components.formatEpochDay
import com.raj.pdfflashcards.ui.theme.BrandColors
import java.io.File
import kotlin.math.roundToInt

private enum class DeckSortOption(val label: String) {
    RECENT("Recent"),
    DUE("Due First"),
    DEADLINE("Deadline"),
    PROGRESS("Progress"),
    NAME("A-Z")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    decks: List<DeckCardSummary>,
    tags: List<TagEntity>,
    dateFormatPattern: String,
    onImportPdf: () -> Unit,
    onImportImages: () -> Unit,
    onOpenDeck: (Long) -> Unit,
    onStudyDeck: (Long) -> Unit,
    onStudyByTag: (Long) -> Unit,
    onOpenSearchEverything: () -> Unit,
    onCreateTag: (String, Long) -> Unit,
    onDeleteTag: (TagEntity) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showArchived by remember { mutableStateOf(false) }
    var importanceFilter by remember { mutableStateOf<ImportanceLevel?>(null) }
    var sortOption by remember { mutableStateOf(DeckSortOption.RECENT) }
    var showTagManager by remember { mutableStateOf(false) }

    val filtered = remember(decks, searchQuery, showArchived, importanceFilter, sortOption) {
        decks.filter { s ->
            s.deck.isArchived == showArchived &&
                (importanceFilter == null || s.deck.importance == importanceFilter) &&
                (searchQuery.isBlank() ||
                    s.deck.name.contains(searchQuery, ignoreCase = true) ||
                    s.deck.subject.contains(searchQuery, ignoreCase = true))
        }.let { list ->
            when (sortOption) {
                DeckSortOption.RECENT -> list.sortedByDescending { it.deck.updatedAt }
                DeckSortOption.DUE -> list.sortedByDescending { it.todayDueCount }
                DeckSortOption.DEADLINE -> list.sortedBy { it.deck.targetDateEpochDay ?: Long.MAX_VALUE }
                DeckSortOption.PROGRESS -> list.sortedByDescending { it.progressPercent }
                DeckSortOption.NAME -> list.sortedBy { it.deck.name.lowercase() }
            }
        }
    }

    if (showTagManager) {
        TagManagerDialog(
            tags = tags,
            onDismiss = { showTagManager = false },
            onCreateTag = onCreateTag,
            onDeleteTag = onDeleteTag,
            onStudyTag = { tagId ->
                showTagManager = false
                onStudyByTag(tagId)
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Flashcard Library", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
                Row {
                    IconButton(onClick = { showTagManager = true }) {
                        Icon(Icons.Rounded.Label, contentDescription = "Manage Tags", tint = BrandColors.Purple)
                    }
                    IconButton(onClick = onOpenSearchEverything) {
                        Icon(Icons.Rounded.Search, contentDescription = "Search Everything", tint = BrandColors.Blue)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = onImportPdf,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import PDF")
                }
                Button(
                    onClick = onImportImages,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Cyan)
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Images")
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Filter decks or tap Search icon for full text...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = !showArchived,
                        onClick = { showArchived = false },
                        label = { Text("Active (${decks.count { !it.deck.isArchived }})") }
                    )
                }
                item {
                    FilterChip(
                        selected = showArchived,
                        onClick = { showArchived = true },
                        label = { Text("Archived (${decks.count { it.deck.isArchived }})") }
                    )
                }
                items(DeckSortOption.entries) { opt ->
                    FilterChip(
                        selected = sortOption == opt,
                        onClick = { sortOption = opt },
                        label = { Text(opt.label) }
                    )
                }
                items(ImportanceLevel.entries) { lvl ->
                    FilterChip(
                        selected = importanceFilter == lvl,
                        onClick = { importanceFilter = if (importanceFilter == lvl) null else lvl },
                        label = { Text(lvl.label) }
                    )
                }
            }
            if (tags.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tags) { tag ->
                        TagChip(tag = tag, onClick = { onStudyByTag(tag.id) })
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                SectionCard {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Rounded.PictureAsPdf, null, tint = BrandColors.Purple, modifier = Modifier.size(48.dp))
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (showArchived) "No archived decks" else "No decks imported yet",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "Tap Import PDF or Import Images above to create your first flashcard deck.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filtered, key = { it.deck.id }) { summary ->
                DeckLibraryCard(
                    summary = summary,
                    datePattern = dateFormatPattern,
                    onOpen = { onOpenDeck(summary.deck.id) },
                    onStudy = { onStudyDeck(summary.deck.id) }
                )
            }
        }
    }
}

@Composable
private fun DeckLibraryCard(
    summary: DeckCardSummary,
    datePattern: String,
    onOpen: () -> Unit,
    onStudy: () -> Unit
) {
    val d = summary.deck
    SectionCard(onClick = onOpen) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(66.dp)
                    .height(88.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(BrandColors.Purple.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                val coverFile = d.coverImagePath?.let { File(it) }
                if (coverFile != null && coverFile.exists()) {
                    AsyncImage(
                        model = coverFile,
                        contentDescription = d.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.PictureAsPdf, null, tint = BrandColors.Purple, modifier = Modifier.size(30.dp))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    d.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (d.subject.isNotBlank()) {
                    Text(
                        d.subject,
                        style = MaterialTheme.typography.labelSmall,
                        color = BrandColors.Blue,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    "${summary.totalPages} pages • ${summary.totalCards} cards (${summary.imageCards} images)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ImportanceBadge(d.importance)
                    DeadlineStatusBadge(summary.deadlineReport.status)
                    if (summary.todayDueCount > 0) {
                        PillBadge("${summary.todayDueCount} due", BrandColors.Pink)
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { (summary.progressPercent / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp)),
            color = BrandColors.Green,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap = StrokeCap.Round
        )
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${summary.completedCards}/${summary.totalCards} (${summary.progressPercent.roundToInt()}%) • Target: ${formatEpochDay(d.targetDateEpochDay, datePattern)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onStudy) {
                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Study")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
fun DeckDetailScreen(
    summary: DeckCardSummary?,
    cardsWithTags: List<FlashcardWithTags>,
    dateFormatPattern: String,
    onBack: () -> Unit,
    onStudyDeck: (Long, StudyMode) -> Unit,
    onUpdateDeck: (DeckEntity) -> Unit,
    onDeleteDeck: (Long) -> Unit,
    onDeleteCards: (List<Long>) -> Unit,
    onAddPdfToDeck: (Long) -> Unit,
    onAddImagesToDeck: (Long) -> Unit,
    onExportDeckCsv: (Long) -> Unit,
    onOpenOriginalPdf: (Long, Int) -> Unit
) {
    if (summary == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            TextButton(onClick = onBack) { Text("Deck not found. Go back") }
        }
        return
    }
    val deck = summary.deck
    var selectedTab by remember { mutableIntStateOf(0) }
    var showMenu by remember { mutableStateOf(false) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var selectionMode by remember { mutableStateOf(false) }
    var selectedCardIds by remember { mutableStateOf(setOf<Long>()) }
    var cardsPendingDeleteConfirm by remember { mutableStateOf<List<Long>>(emptyList()) }

    if (showDatePicker) {
        TargetDatePickerModal(
            initialEpochDay = deck.targetDateEpochDay,
            onDismiss = { showDatePicker = false },
            onDateSelected = { epoch ->
                onUpdateDeck(deck.copy(targetDateEpochDay = epoch))
                showDatePicker = false
            }
        )
    }

    if (showEditDialog) {
        var newName by remember { mutableStateOf(deck.name) }
        var newSubject by remember { mutableStateOf(deck.subject) }
        var newImp by remember { mutableStateOf(deck.importance) }
        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Deck") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("Deck Name") })
                    OutlinedTextField(value = newSubject, onValueChange = { newSubject = it }, label = { Text("Subject") })
                    Text("Importance", fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        ImportanceLevel.entries.forEach { lvl ->
                            FilterChip(selected = newImp == lvl, onClick = { newImp = lvl }, label = { Text(lvl.label) })
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateDeck(deck.copy(name = newName.ifBlank { deck.name }, subject = newSubject, importance = newImp))
                    showEditDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Deck?") },
            text = { Text("Delete \"${deck.name}\" and its ${summary.totalCards} flashcards, extracted images, and internal PDF? This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Red),
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteDeck(deck.id)
                        onBack()
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (cardsPendingDeleteConfirm.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { cardsPendingDeleteConfirm = emptyList() },
            title = { Text("Delete ${cardsPendingDeleteConfirm.size} Card(s)?") },
            text = { Text("Remove the selected flashcard(s) from \"${deck.name}\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Red),
                    onClick = {
                        onDeleteCards(cardsPendingDeleteConfirm)
                        selectedCardIds = selectedCardIds - cardsPendingDeleteConfirm.toSet()
                        if (selectedCardIds.isEmpty()) selectionMode = false
                        cardsPendingDeleteConfirm = emptyList()
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { cardsPendingDeleteConfirm = emptyList() }) { Text("Cancel") }
            }
        )
    }

    val filteredCards = remember(cardsWithTags, selectedTab) {
        when (selectedTab) {
            1 -> cardsWithTags.filter { it.flashcard.cardType == CardType.PDF_PAGE }
            2 -> cardsWithTags.filter { it.flashcard.cardType != CardType.PDF_PAGE }
            3 -> cardsWithTags.filter { it.flashcard.isFormula || it.tags.any { t -> t.name.equals("Formula", true) } }
            4 -> cardsWithTags.filter { it.flashcard.isBookmarked }
            else -> cardsWithTags
        }
    }

    Scaffold(
        topBar = {
            if (selectionMode) {
                TopAppBar(
                    title = { Text("${selectedCardIds.size} selected") },
                    navigationIcon = {
                        IconButton(onClick = {
                            selectionMode = false
                            selectedCardIds = emptySet()
                        }) { Icon(Icons.Rounded.Close, "Cancel selection") }
                    },
                    actions = {
                        IconButton(onClick = {
                            val visibleIds = filteredCards.map { it.flashcard.id }.toSet()
                            selectedCardIds = if (visibleIds.all { it in selectedCardIds }) {
                                selectedCardIds - visibleIds
                            } else {
                                selectedCardIds + visibleIds
                            }
                        }) {
                            Icon(Icons.Rounded.SelectAll, "Select All")
                        }
                        IconButton(
                            enabled = selectedCardIds.isNotEmpty(),
                            onClick = { cardsPendingDeleteConfirm = selectedCardIds.toList() }
                        ) {
                            Icon(
                                Icons.Rounded.Delete,
                                "Delete Selected",
                                tint = if (selectedCardIds.isNotEmpty()) BrandColors.Red else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                )
            } else {
                TopAppBar(
                    title = { Text(deck.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                    },
                    actions = {
                        IconButton(onClick = { selectionMode = true }) {
                            Icon(Icons.Rounded.Checklist, "Select Multiple Cards")
                        }
                        IconButton(onClick = { showMenu = true }) { Icon(Icons.Rounded.MoreVert, "Deck Options") }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("Add PDF to Deck") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                onClick = { showMenu = false; onAddPdfToDeck(deck.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Add Images to Deck") },
                                leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, null) },
                                onClick = { showMenu = false; onAddImagesToDeck(deck.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Select Cards to Delete") },
                                leadingIcon = { Icon(Icons.Rounded.Checklist, null) },
                                onClick = { showMenu = false; selectionMode = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Rename & Importance") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, null) },
                                onClick = { showMenu = false; showEditDialog = true }
                            )
                            DropdownMenuItem(
                                text = { Text("Change Target Date") },
                                leadingIcon = { Icon(Icons.Rounded.PictureAsPdf, null) },
                                onClick = { showMenu = false; showDatePicker = true }
                            )
                            DropdownMenuItem(
                                text = { Text(if (deck.isArchived) "Restore Deck" else "Archive Deck") },
                                leadingIcon = { Icon(if (deck.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, null) },
                                onClick = {
                                    showMenu = false
                                    onUpdateDeck(deck.copy(isArchived = !deck.isArchived))
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Export Deck CSV") },
                                leadingIcon = { Icon(Icons.Rounded.FileDownload, null) },
                                onClick = { showMenu = false; onExportDeckCsv(deck.id) }
                            )
                            DropdownMenuItem(
                                text = { Text("Delete Deck", color = BrandColors.Red) },
                                leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = BrandColors.Red) },
                                onClick = { showMenu = false; showDeleteConfirm = true }
                            )
                        }
                    }
                )
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${summary.totalCards} cards • ${summary.totalPages} pages",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Target: ${formatEpochDay(deck.targetDateEpochDay, dateFormatPattern)}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DeadlineStatusBadge(summary.deadlineReport.status)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onStudyDeck(deck.id, StudyMode.NORMAL) },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null)
                            Spacer(Modifier.width(4.dp))
                            Text("Study Due (${summary.todayDueCount})")
                        }
                        OutlinedButton(
                            onClick = { onStudyDeck(deck.id, StudyMode.PDF_PAGE_REVISION) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("All Pages")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onAddPdfToDeck(deck.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Add, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAddImagesToDeck(deck.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.AddPhotoAlternate, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Images", maxLines = 1)
                        }
                    }
                }
            }

            item {
                val tabs = listOf("All", "Pages", "Images", "Formulas", "Saved")
                TabRow(selectedTabIndex = selectedTab) {
                    tabs.forEachIndexed { idx, title ->
                        Tab(selected = selectedTab == idx, onClick = { selectedTab = idx }, text = { Text(title, maxLines = 1) })
                    }
                }
            }

            items(filteredCards, key = { it.flashcard.id }) { cwt ->
                val c = cwt.flashcard
                val isSelected = c.id in selectedCardIds
                SectionCard(
                    modifier = Modifier
                        .then(
                            if (isSelected) Modifier.border(2.dp, BrandColors.Purple, RoundedCornerShape(20.dp))
                            else Modifier
                        )
                        .combinedClickable(
                            onClick = {
                                if (selectionMode) {
                                    selectedCardIds = if (isSelected) selectedCardIds - c.id else selectedCardIds + c.id
                                } else if (c.sourceDocumentId != null) {
                                    onOpenOriginalPdf(c.sourceDocumentId, c.sourcePageNumber)
                                } else {
                                    onStudyDeck(deck.id, StudyMode.IMAGE_REVISION)
                                }
                            },
                            onLongClick = {
                                selectionMode = true
                                selectedCardIds = selectedCardIds + c.id
                            }
                        )
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (selectionMode) {
                            Checkbox(
                                checked = isSelected,
                                onCheckedChange = { checked ->
                                    selectedCardIds = if (checked) selectedCardIds + c.id else selectedCardIds - c.id
                                }
                            )
                            Spacer(Modifier.width(4.dp))
                        }
                        AsyncImage(
                            model = File(c.imageFilePath),
                            contentDescription = "Page ${c.sourcePageNumber}",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(58.dp)
                                .aspectRatio(0.75f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${c.cardType.label} • Page ${c.sourcePageNumber}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    if (c.isFormula) Icon(Icons.Rounded.Functions, null, tint = BrandColors.Purple, modifier = Modifier.size(18.dp))
                                    if (c.isBookmarked) Icon(Icons.Rounded.Bookmark, null, tint = BrandColors.Orange, modifier = Modifier.size(18.dp))
                                    if (!selectionMode) {
                                        IconButton(
                                            onClick = { cardsPendingDeleteConfirm = listOf(c.id) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete Card",
                                                tint = BrandColors.Red,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                            val snippet = (c.extractedText.ifBlank { c.ocrText }).replace('\n', ' ').take(90)
                            if (snippet.isNotBlank()) {
                                Text(
                                    snippet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(c.memorizationStatus)
                                ImportanceBadge(c.importance)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TagManagerDialog(
    tags: List<TagEntity>,
    onDismiss: () -> Unit,
    onCreateTag: (String, Long) -> Unit,
    onDeleteTag: (TagEntity) -> Unit,
    onStudyTag: (Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    val colors = listOf(0xFF7657F6L, 0xFF3887FFL, 0xFF20C8D7L, 0xFFFF65A5L, 0xFFFF9D45L, 0xFF37C98BL)
    var selectedColor by remember { mutableStateOf(colors.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tag Manager") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("New Tag Name") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        if (name.isNotBlank()) {
                            onCreateTag(name.trim(), selectedColor)
                            name = ""
                        }
                    }) {
                        Icon(Icons.Rounded.Add, "Add")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    colors.forEach { hex ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .then(
                                    if (selectedColor == hex) Modifier.border(2.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier
                                )
                                .clickable { selectedColor = hex }
                        )
                    }
                }
                Text("Tap a tag to study its cards:", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    tags.forEach { t ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TagChip(tag = t, onClick = { onStudyTag(t.id) })
                            IconButton(onClick = { onDeleteTag(t) }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.Delete, "Delete tag", modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchEverythingScreen(
    onSearch: suspend (String) -> List<FlashcardWithTags>,
    onBack: () -> Unit,
    onOpenPdfPage: (Long, Int) -> Unit,
    onStudyDeck: (Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<FlashcardWithTags>>(emptyList()) }

    LaunchedEffect(query) {
        results = onSearch(query)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Everything") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .padding(16.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("PDF name, extracted/OCR text, notes, tag, page #...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(results, key = { it.flashcard.id }) { cwt ->
                    val c = cwt.flashcard
                    SectionCard(onClick = {
                        if (c.sourceDocumentId != null) onOpenPdfPage(c.sourceDocumentId, c.sourcePageNumber)
                        else onStudyDeck(c.deckId)
                    }) {
                        Text(
                            "${c.sourceDocumentName} • Page ${c.sourcePageNumber}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val match = c.extractedText.ifBlank { c.ocrText }.ifBlank { c.personalNotes }
                        if (match.isNotBlank()) {
                            Text(
                                match.take(150),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3
                            )
                        }
                        if (cwt.tags.isNotEmpty()) {
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                cwt.tags.forEach { TagChip(it) }
                            }
                        }
                    }
                }
            }
        }
    }
}
