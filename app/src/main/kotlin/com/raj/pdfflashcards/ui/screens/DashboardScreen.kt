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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.domain.model.DeadlineStatus
import com.raj.pdfflashcards.domain.model.DeckDeadlineReport
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.ui.DashboardUiState
import com.raj.pdfflashcards.ui.PriorityQueueType
import com.raj.pdfflashcards.ui.components.AnimatedProgressRing
import com.raj.pdfflashcards.ui.components.ContributionHeatmap
import com.raj.pdfflashcards.ui.components.DeadlineStatusBadge
import com.raj.pdfflashcards.ui.components.GradientHeroCard
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.formatEpochDay
import com.raj.pdfflashcards.ui.theme.BrandColors
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: DashboardUiState,
    dateFormatPattern: String,
    onImportPdfClick: () -> Unit,
    onImportImagesClick: () -> Unit,
    onStartStudyToday: () -> Unit,
    onContinueLastSession: () -> Unit,
    onOpenDailyPlan: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenPriorityQueue: (PriorityQueueType) -> Unit,
    onOpenDeck: (Long) -> Unit,
    onStudyDeck: (Long) -> Unit
) {
    val greeting = when (LocalTime.now().hour) {
        in 5..11 -> "Good morning, learner!"
        in 12..16 -> "Good afternoon, learner!"
        else -> "Good evening, learner!"
    }
    val todayFormatted = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, $dateFormatPattern"))

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // A. Welcome Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = todayFormatted,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenSearch,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search Everything")
                }
            }
            Spacer(Modifier.height(8.dp))
            Surface(
                color = BrandColors.Purple.copy(alpha = 0.12f),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = BrandColors.Purple,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = state.motivationalMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // B. Main Progress Hero Card
        item {
            GradientHeroCard(colors = listOf(BrandColors.Purple, BrandColors.Blue)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "OVERALL MASTERY",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${state.cardsMemorized} / ${state.totalFlashcards} cards",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${state.totalPdfs} PDFs • ${state.totalPages} pages • ${state.totalImageCards} image cards",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${state.cardsRemaining} cards remaining to study",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandColors.Yellow
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    AnimatedProgressRing(
                        progressFraction = state.overallProgressPercent / 100f,
                        size = 86.dp,
                        strokeWidth = 9.dp,
                        activeColor = BrandColors.Yellow,
                        centerText = "${state.overallProgressPercent.roundToInt()}%"
                    )
                }
            }
        }

        // G. Quick Actions
        item {
            Text(
                "Quick Actions",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                maxItemsInEachRow = 2
            ) {
                QuickActionTile(
                    title = "IMPORT PDF",
                    subtitle = "Pages -> Cards",
                    icon = Icons.Rounded.PictureAsPdf,
                    color = BrandColors.Purple,
                    modifier = Modifier.weight(1f),
                    onClick = onImportPdfClick
                )
                QuickActionTile(
                    title = "IMPORT IMAGES",
                    subtitle = "Diagrams & Photos",
                    icon = Icons.Rounded.AddPhotoAlternate,
                    color = BrandColors.Cyan,
                    modifier = Modifier.weight(1f),
                    onClick = onImportImagesClick
                )
                QuickActionTile(
                    title = "TODAY'S STUDY",
                    subtitle = "${state.todayTarget.remainingToday} due today",
                    icon = Icons.Rounded.PlayArrow,
                    color = BrandColors.Green,
                    modifier = Modifier.weight(1f),
                    onClick = onStartStudyToday
                )
                QuickActionTile(
                    title = "MY DAILY PLAN",
                    subtitle = "Capacity & Queue",
                    icon = Icons.Rounded.EventNote,
                    color = BrandColors.Blue,
                    modifier = Modifier.weight(1f),
                    onClick = onOpenDailyPlan
                )
                QuickActionTile(
                    title = "REVIEW IMPORTANT",
                    subtitle = "${state.priorityCounts.important} marked",
                    icon = Icons.Rounded.Star,
                    color = BrandColors.Orange,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenPriorityQueue(PriorityQueueType.IMPORTANT) }
                )
                QuickActionTile(
                    title = "REVIEW OVERDUE",
                    subtitle = "${state.priorityCounts.overdue} overdue",
                    icon = Icons.Rounded.PriorityHigh,
                    color = BrandColors.Pink,
                    modifier = Modifier.weight(1f),
                    onClick = { onOpenPriorityQueue(PriorityQueueType.OVERDUE) }
                )
            }
            if (state.lastStudiedDeckName != null) {
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = onContinueLastSession,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Blue)
                ) {
                    Icon(Icons.Rounded.Bolt, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("CONTINUE LAST SESSION (${state.lastStudiedDeckName})")
                }
            }
        }

        // C. Today's Study Target
        item {
            val t = state.todayTarget
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            "TODAY'S TARGET",
                            style = MaterialTheme.typography.labelLarge,
                            color = BrandColors.Purple,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            "${t.completedToday} completed • ${t.remainingToday} remaining",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "${t.completionPercent.roundToInt()}%",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = BrandColors.Green
                    )
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (t.completionPercent / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = BrandColors.Green,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TargetMetric("New", t.newCardsPlanned.toString(), BrandColors.Blue)
                    TargetMetric("Revisions", t.revisionCardsPlanned.toString(), BrandColors.Cyan)
                    TargetMetric("Overdue", t.overdueCardsCount.toString(), BrandColors.Pink)
                    TargetMetric("Est. Time", "${t.estimatedRemainingMinutes}m", BrandColors.Orange)
                }
                if (t.isOverCapacity) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        color = BrandColors.Red.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = BrandColors.Red)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Today's required load exceeds your daily capacity (${t.capacityCards} cards). Adjust deadlines or capacity in My Daily Plan.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = BrandColors.Red
                            )
                        }
                    }
                }
            }
        }

        // D. Target Deadlines
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Target Deadlines",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                TextButton(onClick = onOpenDailyPlan) {
                    Text("Daily Plan")
                }
            }
            if (state.deadlineReports.isEmpty()) {
                SectionCard {
                    Text(
                        "No decks yet. Import a PDF and set your exam target date to generate a personalized daily roadmap.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.deadlineReports.forEach { report ->
                        DeadlineReportCard(
                            report = report,
                            datePattern = dateFormatPattern,
                            onClick = { onOpenDeck(report.deckId) },
                            onStudyClick = { onStudyDeck(report.deckId) }
                        )
                    }
                }
            }
        }

        // E. Today's Priority Section
        item {
            val p = state.priorityCounts
            SectionCard {
                Text(
                    "Today's Priority Queue",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                PriorityRow("1. Overdue cards", p.overdue, BrandColors.Red) {
                    onOpenPriorityQueue(PriorityQueueType.OVERDUE)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PriorityRow("2. Important cards", p.important, BrandColors.Pink) {
                    onOpenPriorityQueue(PriorityQueueType.IMPORTANT)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PriorityRow("3. Approaching deadline", p.approachingDeadline, BrandColors.Orange) {
                    onOpenPriorityQueue(PriorityQueueType.APPROACHING_DEADLINE)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PriorityRow("4. Previously difficult", p.difficult, BrandColors.Purple) {
                    onOpenPriorityQueue(PriorityQueueType.DIFFICULT)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PriorityRow("5. Revisions due today", p.dueToday, BrandColors.Cyan) {
                    onOpenPriorityQueue(PriorityQueueType.DUE_TODAY)
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                PriorityRow("6. New cards scheduled", p.newToday, BrandColors.Blue) {
                    onOpenPriorityQueue(PriorityQueueType.NEW_TODAY)
                }
            }
        }

        // F. Study Streak & Contribution Calendar
        item {
            SectionCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.LocalFireDepartment,
                            contentDescription = null,
                            tint = BrandColors.Orange,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Study Streak & Activity",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        "${state.streakInfo.currentStreak} day streak",
                        style = MaterialTheme.typography.labelLarge,
                        color = BrandColors.Orange,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TargetMetric("Current", "${state.streakInfo.currentStreak}d", BrandColors.Orange)
                    TargetMetric("Longest", "${state.streakInfo.longestStreak}d", BrandColors.Purple)
                    TargetMetric("Study Days", "${state.streakInfo.totalStudyDays}", BrandColors.Green)
                    TargetMetric("Week", "${state.weeklyActiveDays}/7d", BrandColors.Cyan)
                    TargetMetric("Total Time", "${state.totalStudyMinutes}m", BrandColors.Blue)
                }
                Spacer(Modifier.height(14.dp))
                ContributionHeatmap(activityByEpochDay = state.streakInfo.activityByEpochDay)
            }
        }

        // H. Smart Recommendations
        if (state.smartRecommendations.isNotEmpty()) {
            item {
                SectionCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Psychology, contentDescription = null, tint = BrandColors.Cyan)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Smart Study Recommendations",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    state.smartRecommendations.forEach { rec ->
                        Row(
                            modifier = Modifier.padding(vertical = 4.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Text("• ", fontWeight = FontWeight.Bold, color = BrandColors.Cyan)
                            Text(rec, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    subtitle: String,
    icon: ImageVector,
    color: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable { onClick() },
        shape = RoundedCornerShape(18.dp),
        color = color.copy(alpha = 0.13f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(color),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun TargetMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun DeadlineReportCard(
    report: DeckDeadlineReport,
    datePattern: String,
    onClick: () -> Unit,
    onStudyClick: () -> Unit
) {
    SectionCard(onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    report.deckName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        Icons.Rounded.CalendarToday,
                        contentDescription = null,
                        modifier = Modifier.size(13.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        "Target: ${formatEpochDay(report.targetDateEpochDay, datePattern)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            DeadlineStatusBadge(report.status)
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            TargetMetric("Total", report.totalCards.toString(), BrandColors.Blue)
            TargetMetric("Studied", report.memorizedAtLeastOnce.toString(), BrandColors.Green)
            TargetMetric("Left", report.remainingFirstReviews.toString(), BrandColors.Orange)
            TargetMetric("Days", report.daysRemaining?.toString() ?: "—", BrandColors.Purple)
            TargetMetric("Req/day", report.requiredNewCardsPerDay.toString(), BrandColors.Pink)
        }
        if (report.warningMessage != null) {
            Spacer(Modifier.height(8.dp))
            Text(
                report.warningMessage,
                style = MaterialTheme.typography.labelSmall,
                color = if (report.status == DeadlineStatus.AT_RISK) BrandColors.Red else BrandColors.Orange
            )
        }
        Spacer(Modifier.height(8.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onStudyClick) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Study Deck")
            }
        }
    }
}

@Composable
private fun PriorityRow(
    title: String,
    count: Int,
    color: Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(
                color = color.copy(alpha = 0.16f),
                shape = RoundedCornerShape(999.dp)
            ) {
                Text(
                    "$count",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = color
                )
            }
            Spacer(Modifier.width(4.dp))
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
