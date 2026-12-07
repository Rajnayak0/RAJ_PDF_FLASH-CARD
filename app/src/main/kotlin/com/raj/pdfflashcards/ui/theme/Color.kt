package com.raj.pdfflashcards.ui.theme

import androidx.compose.ui.graphics.Color
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.MemorizationStatus

object BrandColors {
    val Purple = Color(0xFF7657F6)
    val Blue = Color(0xFF3887FF)
    val Cyan = Color(0xFF20C8D7)
    val Pink = Color(0xFFFF65A5)
    val Orange = Color(0xFFFF9D45)
    val Yellow = Color(0xFFFFC94A)
    val Green = Color(0xFF37C98B)
    val Red = Color(0xFFFF5263)

    val LightBackground = Color(0xFFF7F7FC)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFEDEFF8)

    val DarkBackground = Color(0xFF111322)
    val DarkSurface = Color(0xFF1B1E34)
    val DarkSurfaceVariant = Color(0xFF252946)

    val TextOnLight = Color(0xFF15182C)
    val TextMutedLight = Color(0xFF636884)
    val TextOnDark = Color(0xFFF3F4FA)
    val TextMutedDark = Color(0xFFA2A7C3)
}

fun importanceColor(level: ImportanceLevel): Color = when (level) {
    ImportanceLevel.NORMAL -> BrandColors.Blue
    ImportanceLevel.IMPORTANT -> BrandColors.Cyan
    ImportanceLevel.VERY_IMPORTANT -> BrandColors.Orange
    ImportanceLevel.CRITICAL -> BrandColors.Pink
}

fun statusColor(status: MemorizationStatus): Color = when (status) {
    MemorizationStatus.NEW -> BrandColors.Blue
    MemorizationStatus.LEARNING -> BrandColors.Orange
    MemorizationStatus.REVIEW -> BrandColors.Cyan
    MemorizationStatus.DIFFICULT -> BrandColors.Pink
    MemorizationStatus.OVERDUE -> BrandColors.Red
    MemorizationStatus.SUSPENDED -> Color(0xFF8C91A8)
    MemorizationStatus.MATURE -> BrandColors.Green
}
