package com.raj.pdfflashcards.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.domain.model.DeadlineStatus
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.raj.pdfflashcards.ui.theme.BrandColors
import com.raj.pdfflashcards.ui.theme.importanceColor
import com.raj.pdfflashcards.ui.theme.statusColor
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun GradientHeroCard(
    colors: List<Color>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        shadowElevation = 6.dp
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(colors))
                .padding(18.dp)
        ) {
            Column(content = content)
        }
    }
}

@Composable
fun SectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardModifier = if (onClick != null) {
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable { onClick() }
    } else {
        modifier.fillMaxWidth()
    }
    Card(
        modifier = cardModifier,
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun AnimatedProgressRing(
    progressFraction: Float,
    size: Dp = 84.dp,
    strokeWidth: Dp = 9.dp,
    activeColor: Color = BrandColors.Green,
    trackColor: Color = Color.White.copy(alpha = 0.25f),
    centerText: String,
    textColor: Color = Color.White
) {
    val animated by animateFloatAsState(
        targetValue = progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "ring"
    )
    Box(
        modifier = Modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
            val pad = strokeWidth.toPx() / 2f
            val arcSize = Size(this.size.width - strokeWidth.toPx(), this.size.height - strokeWidth.toPx())
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = 360f * animated,
                useCenter = false,
                topLeft = Offset(pad, pad),
                size = arcSize,
                style = stroke
            )
        }
        Text(
            text = centerText,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.ExtraBold,
            color = textColor
        )
    }
}

@Composable
fun PillBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun ImportanceBadge(level: ImportanceLevel) {
    PillBadge(text = level.label, color = importanceColor(level))
}

@Composable
fun StatusBadge(status: MemorizationStatus) {
    PillBadge(text = status.label, color = statusColor(status))
}

@Composable
fun DeadlineStatusBadge(status: DeadlineStatus) {
    val color = when (status) {
        DeadlineStatus.ON_TRACK -> BrandColors.Green
        DeadlineStatus.FALLING_BEHIND -> BrandColors.Orange
        DeadlineStatus.AT_RISK -> BrandColors.Red
        DeadlineStatus.COMPLETED -> BrandColors.Cyan
        DeadlineStatus.NO_DEADLINE -> BrandColors.Blue
    }
    PillBadge(text = status.label, color = color)
}

@Composable
fun TagChip(
    tag: TagEntity,
    onClick: (() -> Unit)? = null
) {
    val c = Color(tag.colorHex)
    Surface(
        modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier,
        color = c.copy(alpha = 0.16f),
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(c)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = tag.name,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = c,
                maxLines = 1
            )
        }
    }
}

@Composable
fun ContributionHeatmap(
    activityByEpochDay: Map<Long, Int>,
    weeks: Int = 14,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now()
    val totalDays = weeks * 7
    val startDate = today.minusDays((totalDays - 1).toLong())
    val baseEmpty = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            for (w in 0 until weeks) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (d in 0 until 7) {
                        val date = startDate.plusDays((w * 7 + d).toLong())
                        val count = activityByEpochDay[date.toEpochDay()] ?: 0
                        val cellColor = when {
                            count == 0 -> baseEmpty
                            count <= 5 -> BrandColors.Green.copy(alpha = 0.35f)
                            count <= 15 -> BrandColors.Green.copy(alpha = 0.62f)
                            count <= 30 -> BrandColors.Green.copy(alpha = 0.85f)
                            else -> BrandColors.Cyan
                        }
                        val isToday = date == today
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(cellColor)
                                .then(
                                    if (isToday) Modifier.border(1.dp, BrandColors.Purple, RoundedCornerShape(3.dp))
                                    else Modifier
                                )
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "Last $weeks weeks activity",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text("Less", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                listOf(
                    baseEmpty,
                    BrandColors.Green.copy(alpha = 0.35f),
                    BrandColors.Green.copy(alpha = 0.65f),
                    BrandColors.Green,
                    BrandColors.Cyan
                ).forEach { c ->
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(c)
                    )
                }
                Text("More", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TargetDatePickerModal(
    initialEpochDay: Long?,
    onDismiss: () -> Unit,
    onDateSelected: (Long?) -> Unit
) {
    val initialMillis = initialEpochDay?.let {
        LocalDate.ofEpochDay(it).atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli()
    } ?: (System.currentTimeMillis() + 30L * 86_400_000L)

    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            Button(onClick = {
                val millis = state.selectedDateMillis
                val epochDay = millis?.let {
                    Instant.ofEpochMilli(it).atZone(ZoneId.of("UTC")).toLocalDate().toEpochDay()
                }
                onDateSelected(epochDay)
            }) {
                Text("Save Date")
            }
        },
        dismissButton = {
            Row {
                TextButton(onClick = { onDateSelected(null) }) { Text("Clear") }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    ) {
        DatePicker(state = state)
    }
}

fun formatEpochDay(epochDay: Long?, pattern: String = "dd MMM yyyy"): String {
    if (epochDay == null) return "No deadline"
    return runCatching {
        LocalDate.ofEpochDay(epochDay).format(DateTimeFormatter.ofPattern(pattern))
    }.getOrDefault(LocalDate.ofEpochDay(epochDay).toString())
}

fun formatBytes(bytes: Long): String {
    return when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> "${"%.1f".format(bytes / (1024.0 * 1024.0))} MB"
    }
}

fun formatDurationMinutes(ms: Long): String {
    val mins = (ms / 60_000L).toInt()
    val secs = ((ms % 60_000L) / 1000L).toInt()
    return if (mins > 0) "${mins}m ${secs}s" else "${secs}s"
}
