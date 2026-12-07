package com.raj.pdfflashcards.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.preferences.AppPreferences
import com.raj.pdfflashcards.domain.scheduler.DeadlinePlanner
import com.raj.pdfflashcards.ui.DashboardUiState
import com.raj.pdfflashcards.ui.components.GradientHeroCard
import com.raj.pdfflashcards.ui.components.ImportanceBadge
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.StatusBadge
import com.raj.pdfflashcards.ui.theme.BrandColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyPlanScreen(
    dashboardState: DashboardUiState,
    decks: List<DeckEntity>,
    cards: List<FlashcardEntity>,
    preferences: AppPreferences,
    onBack: () -> Unit,
    onStartAll: () -> Unit,
    onStartNew: () -> Unit,
    onStartRevisions: () -> Unit,
    onPostponeCard: (Long) -> Unit,
    onUpdateCapacity: (dailyNew: Int, dailyRev: Int, minutes: Int) -> Unit
) {
    val t = dashboardState.todayTarget
    val plannedQueue = remember(decks, cards, preferences) {
        DeadlinePlanner.buildDailyStudyQueue(
            decks = decks,
            cards = cards,
            dailyNewLimit = preferences.dailyNewLimit,
            dailyReviewLimit = preferences.dailyReviewLimit
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("MY DAILY PLAN") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                }
            )
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                GradientHeroCard(colors = listOf(BrandColors.Blue, BrandColors.Purple)) {
                    Text("TODAY'S STUDY PLAN", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "${t.remainingToday} cards remaining • ~${t.estimatedRemainingMinutes} min",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color.White
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        PlanMetric("New", "${t.newCardsPlanned}")
                        PlanMetric("Revisions", "${t.revisionCardsPlanned}")
                        PlanMetric("Overdue", "${t.overdueCardsCount}")
                        PlanMetric("Important", "${t.importantDueCount}")
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = onStartAll,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Green)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start All", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = onStartNew,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("New") }
                        OutlinedButton(
                            onClick = onStartRevisions,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) { Text("Revisions") }
                    }
                }
            }

            item {
                SectionCard {
                    Text("Adjust Daily Capacity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(8.dp))
                    Text("Daily New Cards Limit: ${preferences.dailyNewLimit}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = preferences.dailyNewLimit.toFloat(),
                        onValueChange = {
                            onUpdateCapacity(it.roundToInt(), preferences.dailyReviewLimit, preferences.dailyCapacityMinutes)
                        },
                        valueRange = 5f..150f
                    )
                    Text("Daily Revision Limit: ${preferences.dailyReviewLimit}", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = preferences.dailyReviewLimit.toFloat(),
                        onValueChange = {
                            onUpdateCapacity(preferences.dailyNewLimit, it.roundToInt(), preferences.dailyCapacityMinutes)
                        },
                        valueRange = 10f..400f
                    )
                    Text("Daily Study Duration Target: ${preferences.dailyCapacityMinutes} min", style = MaterialTheme.typography.bodyMedium)
                    Slider(
                        value = preferences.dailyCapacityMinutes.toFloat(),
                        onValueChange = {
                            onUpdateCapacity(preferences.dailyNewLimit, preferences.dailyReviewLimit, it.roundToInt())
                        },
                        valueRange = 10f..240f
                    )
                }
            }

            item {
                Text(
                    "Prioritized Queue (${plannedQueue.size} cards)",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            items(plannedQueue.take(40), key = { it.id }) { card ->
                SectionCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "${card.sourceDocumentName} • Page ${card.sourcePageNumber}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                StatusBadge(card.memorizationStatus)
                                ImportanceBadge(card.importance)
                            }
                        }
                        TextButton(onClick = { onPostponeCard(card.id) }) {
                            Icon(Icons.Rounded.Schedule, null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Postpone")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanMetric(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
    }
}
