package com.raj.pdfflashcards.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RocketLaunch
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.ui.theme.BrandColors
import kotlinx.coroutines.launch

private data class OnboardingPage(
    val title: String,
    val subtitle: String,
    val description: String,
    val icon: ImageVector,
    val gradient: List<Color>
)

private val onboardingPages = listOf(
    OnboardingPage(
        title = "Welcome",
        subtitle = "Your PDFs are now your flashcards.",
        description = "Every single PDF page—including formulas, diagrams, tables, and photos—automatically becomes a crisp, study-ready flashcard.",
        icon = Icons.Rounded.PictureAsPdf,
        gradient = listOf(BrandColors.Purple, BrandColors.Blue)
    ),
    OnboardingPage(
        title = "Smart Memorization",
        subtitle = "Intelligent spaced repetition.",
        description = "Powered by FSRS & SM-2 scheduling. Rate cards Again, Hard, Good, or Easy—or schedule custom extra repetitions in any session.",
        icon = Icons.Rounded.AutoAwesome,
        gradient = listOf(BrandColors.Blue, BrandColors.Cyan)
    ),
    OnboardingPage(
        title = "Your Target Date",
        subtitle = "Exam deadline? We plan every day.",
        description = "Set your exam or mastery date and RAJ PDF Flashcards automatically calculates your daily new cards and revisions so you finish on time.",
        icon = Icons.Rounded.CalendarMonth,
        gradient = listOf(BrandColors.Cyan, BrandColors.Green)
    ),
    OnboardingPage(
        title = "Daily Reminders",
        subtitle = "Stay consistent, effortlessly.",
        description = "Receive custom scheduled notifications and optional phone-pickup motion reminders while keeping all documents 100% private offline.",
        icon = Icons.Rounded.NotificationsActive,
        gradient = listOf(BrandColors.Orange, BrandColors.Pink)
    ),
    OnboardingPage(
        title = "Start Learning",
        subtitle = "Turn Every Page Into Knowledge.",
        description = "Import your first PDF or image deck, track streaks and analytics, and remember everything before your deadline.",
        icon = Icons.Rounded.RocketLaunch,
        gradient = listOf(BrandColors.Purple, BrandColors.Pink)
    )
)

@Composable
fun OnboardingScreen(
    onFinish: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { onboardingPages.size })
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "RAJ PDF Flashcards",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                if (pagerState.currentPage < onboardingPages.lastIndex) {
                    TextButton(onClick = onFinish) {
                        Text("Skip")
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f)
            ) { idx ->
                val page = onboardingPages[idx]
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Surface(
                        modifier = Modifier.size(164.dp),
                        shape = RoundedCornerShape(42.dp),
                        shadowElevation = 14.dp
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Brush.linearGradient(page.gradient)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = page.icon,
                                contentDescription = page.title,
                                tint = Color.White,
                                modifier = Modifier.size(84.dp)
                            )
                        }
                    }

                    Spacer(Modifier.height(32.dp))
                    Text(
                        text = page.title.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = page.gradient.first(),
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = page.subtitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = page.description,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Page indicators
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(onboardingPages.size) { i ->
                    val selected = pagerState.currentPage == i
                    Box(
                        modifier = Modifier
                            .height(8.dp)
                            .width(if (selected) 26.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (selected) BrandColors.Purple
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                    )
                }
            }

            Spacer(Modifier.height(24.dp))

            val isLast = pagerState.currentPage == onboardingPages.lastIndex
            Button(
                onClick = {
                    if (isLast) {
                        onFinish()
                    } else {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isLast) BrandColors.Purple else BrandColors.Blue
                )
            ) {
                Text(
                    text = if (isLast) "START MY JOURNEY" else "NEXT",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
