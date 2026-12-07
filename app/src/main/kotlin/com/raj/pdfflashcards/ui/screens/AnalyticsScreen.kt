package com.raj.pdfflashcards.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.ui.AnalyticsPeriod
import com.raj.pdfflashcards.ui.AnalyticsUiState
import com.raj.pdfflashcards.ui.components.ContributionHeatmap
import com.raj.pdfflashcards.ui.components.GradientHeroCard
import com.raj.pdfflashcards.ui.components.PillBadge
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.TagChip
import com.raj.pdfflashcards.ui.theme.BrandColors
import com.raj.pdfflashcards.ui.theme.statusColor
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnalyticsScreen(
    state: AnalyticsUiState,
    decks: List<DeckEntity>,
    achievements: List<AchievementEntity>,
    onSelectPeriod: (AnalyticsPeriod) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Analytics & Mastery", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(AnalyticsPeriod.entries) { period ->
                    FilterChip(
                        selected = state.period == period,
                        onClick = { onSelectPeriod(period) },
                        label = { Text(period.label) }
                    )
                }
            }
        }

        // Daily Challenge Banner
        item {
            val pct = (state.dailyChallengeDone.toFloat() / state.dailyChallengeTarget.coerceAtLeast(1)).coerceIn(0f, 1f)
            GradientHeroCard(colors = listOf(BrandColors.Cyan, BrandColors.Blue)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("DAILY CHALLENGE", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                        Text(
                            "${state.dailyChallengeDone} / ${state.dailyChallengeTarget} Reviews Today",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                    }
                    Icon(Icons.Rounded.EmojiEvents, null, tint = BrandColors.Yellow, modifier = Modifier.size(36.dp))
                }
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { pct },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = BrandColors.Yellow,
                    trackColor = Color.White.copy(alpha = 0.25f),
                    strokeCap = StrokeCap.Round
                )
            }
        }

        // Accuracy & Review Breakdown Donut Chart
        item {
            SectionCard {
                Text("Review Accuracy & Forgotten %", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(modifier = Modifier.size(110.dp), contentAlignment = Alignment.Center) {
                        val total = state.totalReviews.coerceAtLeast(1).toFloat()
                        val goodSweep = (state.rememberedCount / total) * 360f
                        val hardSweep = (state.hardCount / total) * 360f
                        val againSweep = (state.forgottenCount / total) * 360f
                        val trackColor = MaterialTheme.colorScheme.surfaceVariant
                        Canvas(modifier = Modifier.size(110.dp)) {
                            val stroke = Stroke(width = 16.dp.toPx(), cap = StrokeCap.Butt)
                            val inset = 8.dp.toPx()
                            val sz = Size(size.width - inset * 2, size.height - inset * 2)
                            if (state.totalReviews == 0) {
                                drawArc(trackColor, 0f, 360f, false, Offset(inset, inset), sz, style = stroke)
                            } else {
                                var start = -90f
                                drawArc(BrandColors.Green, start, goodSweep, false, Offset(inset, inset), sz, style = stroke)
                                start += goodSweep
                                drawArc(BrandColors.Orange, start, hardSweep, false, Offset(inset, inset), sz, style = stroke)
                                start += hardSweep
                                drawArc(BrandColors.Red, start, againSweep, false, Offset(inset, inset), sz, style = stroke)
                            }
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${state.accuracyPercent.roundToInt()}%", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                            Text("Accuracy", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(18.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LegendItem("Remembered", "${state.rememberedCount}", BrandColors.Green)
                        LegendItem("Hard", "${state.hardCount}", BrandColors.Orange)
                        LegendItem("Forgotten (${state.forgottenPercent.roundToInt()}%)", "${state.forgottenCount}", BrandColors.Red)
                        LegendItem("Study Time", "${state.studyMinutesInPeriod} min", BrandColors.Purple)
                    }
                }
            }
        }

        // Daily Study Time Bar Chart
        item {
            SectionCard {
                Text("Daily Study Time (Minutes)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                val series = state.dailyMinutesSeries
                val maxMin = max(1, series.maxOfOrNull { it.second } ?: 1)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(130.dp)
                ) {
                    if (series.isEmpty()) return@Canvas
                    val barCount = series.size
                    val slotWidth = size.width / barCount
                    val barW = (slotWidth * 0.58f).coerceAtLeast(6f)
                    series.forEachIndexed { idx, (_, mins) ->
                        val frac = mins.toFloat() / maxMin.toFloat()
                        val barH = (size.height - 10f) * frac
                        val left = idx * slotWidth + (slotWidth - barW) / 2f
                        drawRoundRect(
                            color = if (mins > 0) BrandColors.Purple else Color.Gray.copy(alpha = 0.22f),
                            topLeft = Offset(left, size.height - barH.coerceAtLeast(6f)),
                            size = Size(barW, barH.coerceAtLeast(6f))
                        )
                    }
                }
                if (series.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(series.first().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Peak: ${maxMin}m", style = MaterialTheme.typography.labelSmall, color = BrandColors.Purple, fontWeight = FontWeight.Bold)
                        Text(series.last().first, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // Memorization Status Breakdown
        item {
            SectionCard {
                Text("Memorization Status Distribution", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                val totalCards = state.statusDistribution.values.sum().coerceAtLeast(1)
                MemorizationStatus.entries.forEach { st ->
                    val count = state.statusDistribution[st] ?: 0
                    val color = statusColor(st)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(st.label, modifier = Modifier.width(88.dp), style = MaterialTheme.typography.bodyMedium)
                        LinearProgressIndicator(
                            progress = { count.toFloat() / totalCards },
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = color,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("$count", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = color)
                    }
                }
            }
        }

        // Deck-wise & Tag-wise Progress
        item {
            SectionCard {
                Text("Deck Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (state.deckProgress.isEmpty()) {
                    Text("No decks imported yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    state.deckProgress.forEach { dp ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dp.deck.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text("${dp.completedCards}/${dp.totalCards} (${dp.progressPercent.roundToInt()}%)", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { (dp.progressPercent / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = BrandColors.Blue,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
                if (state.tagProgress.isNotEmpty()) {
                    Spacer(Modifier.height(12.dp))
                    Text("Tag Progress", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        state.tagProgress.forEach { (tag, total, studied) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TagChip(tag)
                                Spacer(Modifier.width(4.dp))
                                Text("$studied/$total", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Streak & Calendar View
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocalFireDepartment, null, tint = BrandColors.Orange)
                    Spacer(Modifier.width(8.dp))
                    Text("Activity Heatmap", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                ContributionHeatmap(activityByEpochDay = state.streakInfo.activityByEpochDay)
            }
        }

        item {
            MonthlyStudyCalendarCard(
                activityByEpochDay = state.streakInfo.activityByEpochDay,
                decks = decks
            )
        }

        // Achievements
        item {
            SectionCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.WorkspacePremium, null, tint = BrandColors.Yellow)
                    Spacer(Modifier.width(8.dp))
                    Text("Achievements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                achievements.forEach { ach ->
                    val unlocked = ach.unlockedAt != null
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(if (unlocked) BrandColors.Yellow.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = if (unlocked) BrandColors.Orange else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(ach.title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyLarge)
                            Text(ach.description, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        PillBadge(
                            text = if (unlocked) "UNLOCKED" else "${ach.currentValue}/${ach.targetValue}",
                            color = if (unlocked) BrandColors.Green else BrandColors.Blue
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendItem(label: String, value: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text("$label: ", style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold, color = color)
    }
}

@Composable
private fun MonthlyStudyCalendarCard(
    activityByEpochDay: Map<Long, Int>,
    decks: List<DeckEntity>
) {
    val ym = YearMonth.now()
    val firstDay = ym.atDay(1)
    val daysInMonth = ym.lengthOfMonth()
    val leadingBlanks = (firstDay.dayOfWeek.value - 1) // Mon=0..Sun=6
    val deadlineDays = decks.mapNotNull { it.targetDateEpochDay }.toSet()

    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.CalendarMonth, null, tint = BrandColors.Blue)
            Spacer(Modifier.width(8.dp))
            Text("${ym.month.name.lowercase().replaceFirstChar { it.uppercase() }} ${ym.year} Schedule", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("M", "T", "W", "T", "F", "S", "S").forEach { d ->
                Text(d, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }
        Spacer(Modifier.height(6.dp))
        val totalCells = leadingBlanks + daysInMonth
        val rows = (totalCells + 6) / 7
        for (r in 0 until rows) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in 0 until 7) {
                    val idx = r * 7 + c
                    val dayNum = idx - leadingBlanks + 1
                    if (dayNum < 1 || dayNum > daysInMonth) {
                        Spacer(Modifier.weight(1f))
                    } else {
                        val date = ym.atDay(dayNum)
                        val epoch = date.toEpochDay()
                        val studiedCount = activityByEpochDay[epoch] ?: 0
                        val hasDeadline = epoch in deadlineDays
                        val bg = when {
                            hasDeadline -> BrandColors.Pink.copy(alpha = 0.24f)
                            studiedCount > 0 -> BrandColors.Green.copy(alpha = 0.24f)
                            date == LocalDate.now() -> BrandColors.Purple.copy(alpha = 0.16f)
                            else -> Color.Transparent
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(32.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(bg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                "$dayNum",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (date == LocalDate.now() || hasDeadline) FontWeight.ExtraBold else FontWeight.Normal,
                                color = if (hasDeadline) BrandColors.Pink else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            PillBadge("Green = Studied", BrandColors.Green)
            PillBadge("Pink = Target Deadline", BrandColors.Pink)
        }
    }
}
