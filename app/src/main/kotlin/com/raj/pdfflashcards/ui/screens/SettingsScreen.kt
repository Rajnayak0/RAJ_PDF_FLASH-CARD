package com.raj.pdfflashcards.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.raj.pdfflashcards.data.preferences.AppPreferences
import com.raj.pdfflashcards.domain.model.ColorThemePreset
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.model.StorageStats
import com.raj.pdfflashcards.domain.model.StudyMode
import com.raj.pdfflashcards.domain.model.ThemeMode
import com.raj.pdfflashcards.ui.components.SectionCard
import com.raj.pdfflashcards.ui.components.formatBytes
import com.raj.pdfflashcards.ui.theme.BrandColors
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    preferences: AppPreferences,
    storageStats: StorageStats,
    onUpdateAppearance: (ThemeMode?, ColorThemePreset?, Boolean?, Boolean?, Float?) -> Unit,
    onUpdateStudy: (StudyMode?, Int?, Int?, Int?, ReviewRating?, ReviewRating?, ReviewRating?, ReviewRating?, Int?, Int?, SchedulerAlgorithm?) -> Unit,
    onUpdateReminder: (Boolean?, Int?, Int?, Int?, String?, Boolean, Boolean?, Int?, Int?) -> Unit,
    onUpdateMotion: (Boolean?, Float?, Int?) -> Unit,
    onTestReminder: () -> Unit,
    onUpdateGeneral: (Int?, String?, String?) -> Unit,
    onClearCache: () -> Unit,
    onBackupZip: () -> Unit,
    onRestoreZip: () -> Unit,
    onExportCsv: () -> Unit,
    onExportJson: () -> Unit
) {
    val context = LocalContext.current
    var showTimePicker by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onUpdateReminder(true, null, null, null, null, false, null, null, null)
        }
    }

    val ringtoneLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            @Suppress("DEPRECATION")
            val uri: Uri? = res.data?.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
            onUpdateReminder(null, null, null, null, uri?.toString(), uri == null, null, null, null)
        }
    }

    fun requestNotifIfNeededAndEnable(enable: Boolean, onAllowed: () -> Unit) {
        if (!enable) {
            onAllowed()
            return
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!ok) {
                notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }
        onAllowed()
    }

    if (showTimePicker) {
        val tpState = rememberTimePickerState(
            initialHour = preferences.reminderHour,
            initialMinute = preferences.reminderMinute,
            is24Hour = false
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Daily Reminder Time") },
            text = { TimePicker(state = tpState) },
            confirmButton = {
                Button(onClick = {
                    onUpdateReminder(null, tpState.hour, tpState.minute, null, null, false, null, null, null)
                    showTimePicker = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showTimePicker = false }) { Text("Cancel") } }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            icon = { Icon(Icons.Rounded.PrivacyTip, null, tint = BrandColors.Green) },
            title = { Text("100% Local & Private") },
            text = {
                Text(
                    "All imported PDFs, extracted images, OCR text, personal notes, and study analytics remain strictly on your device in app-private storage.\n\n" +
                        "RAJ PDF Flashcards works completely offline without user accounts, cloud servers, ads, or trackers, and never requests contacts, camera, microphone, or location permissions."
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Got it") } }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("RAJ PDF Flashcards") },
            text = {
                Text("Version 1.0.0\nTagline: Turn Every Page Into Knowledge. Remember Everything.\n\nBuilt with Kotlin, Jetpack Compose, Material 3, Room, DataStore, WorkManager, PDFBox-Android & offline ML Kit OCR.")
            },
            confirmButton = { TextButton(onClick = { showAboutDialog = false }) { Text("Close") } }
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
            Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.ExtraBold)
        }

        // 1. APPEARANCE
        item {
            SectionCard {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandColors.Purple)
                Spacer(Modifier.height(10.dp))
                Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = preferences.themeMode == mode,
                            onClick = { onUpdateAppearance(mode, null, null, null, null) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Colour Palette", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ColorThemePreset.entries.forEach { preset ->
                        FilterChip(
                            selected = preferences.colorTheme == preset,
                            onClick = { onUpdateAppearance(null, preset, null, null, null) },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Card Swipe Animations",
                    checked = preferences.cardAnimationsEnabled,
                    onCheckedChange = { onUpdateAppearance(null, null, it, null, null) }
                )
                SettingSwitchRow(
                    title = "Reduced Animations (Accessibility)",
                    checked = preferences.reducedAnimations,
                    onCheckedChange = { onUpdateAppearance(null, null, null, it, null) }
                )
                Text("Font Size Scale: ${"%.0f".format(preferences.fontScale * 100)}%", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.fontScale,
                    onValueChange = { onUpdateAppearance(null, null, null, null, it) },
                    valueRange = 0.85f..1.35f
                )
            }
        }

        // 2. STUDY SETTINGS
        item {
            SectionCard {
                Text("Study & Spaced Repetition", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandColors.Blue)
                Spacer(Modifier.height(10.dp))
                Text("Scheduling Algorithm", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SchedulerAlgorithm.entries.forEach { alg ->
                        FilterChip(
                            selected = preferences.schedulerAlgorithm == alg,
                            onClick = { onUpdateStudy(null, null, null, null, null, null, null, null, null, null, alg) },
                            label = { Text(alg.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Default Study Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    StudyMode.entries.take(5).forEach { mode ->
                        FilterChip(
                            selected = preferences.defaultStudyMode == mode,
                            onClick = { onUpdateStudy(mode, null, null, null, null, null, null, null, null, null, null) },
                            label = { Text(mode.label) }
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Daily New Card Limit: ${preferences.dailyNewLimit}", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.dailyNewLimit.toFloat(),
                    onValueChange = { onUpdateStudy(null, it.roundToInt(), null, null, null, null, null, null, null, null, null) },
                    valueRange = 5f..150f
                )
                Text("Daily Review Limit: ${preferences.dailyReviewLimit}", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.dailyReviewLimit.toFloat(),
                    onValueChange = { onUpdateStudy(null, null, it.roundToInt(), null, null, null, null, null, null, null, null) },
                    valueRange = 10f..400f
                )
                Text("Max Extra Repetitions per Card: ${preferences.maxExtraRepetitions}", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.maxExtraRepetitions.toFloat(),
                    onValueChange = { onUpdateStudy(null, null, null, null, null, null, null, null, null, it.roundToInt(), null) },
                    valueRange = 1f..20f
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Text("Swipe Gesture Actions", style = MaterialTheme.typography.labelLarge)
                SwipeDirectionPicker("Swipe Left", preferences.swipeLeftAction) {
                    onUpdateStudy(null, null, null, null, it, null, null, null, null, null, null)
                }
                SwipeDirectionPicker("Swipe Up", preferences.swipeUpAction) {
                    onUpdateStudy(null, null, null, null, null, it, null, null, null, null, null)
                }
                SwipeDirectionPicker("Swipe Right", preferences.swipeRightAction) {
                    onUpdateStudy(null, null, null, null, null, null, it, null, null, null, null)
                }
                SwipeDirectionPicker("Swipe Down", preferences.swipeDownAction) {
                    onUpdateStudy(null, null, null, null, null, null, null, it, null, null, null)
                }
            }
        }

        // 3. REMINDER & MOTION SETTINGS
        item {
            SectionCard {
                Text("Daily Reminders & Motion Sensor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandColors.Orange)
                Spacer(Modifier.height(8.dp))
                SettingSwitchRow(
                    title = "Daily Study Notification",
                    checked = preferences.reminderEnabled,
                    onCheckedChange = { enable ->
                        requestNotifIfNeededAndEnable(enable) {
                            onUpdateReminder(enable, null, null, null, null, false, null, null, null)
                        }
                    }
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showTimePicker = true }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Reminder Time", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "%02d:%02d".format(preferences.reminderHour, preferences.reminderMinute),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = BrandColors.Purple
                    )
                }
                Text("Days of Week", style = MaterialTheme.typography.labelLarge)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf("M", "T", "W", "T", "F", "S", "S").forEachIndexed { bit, label ->
                        val active = (preferences.reminderDaysMask and (1 shl bit)) != 0
                        FilterChip(
                            selected = active,
                            onClick = {
                                val nextMask = preferences.reminderDaysMask xor (1 shl bit)
                                onUpdateReminder(null, null, null, nextMask, null, false, null, null, null)
                            },
                            label = { Text(label) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_NOTIFICATION)
                                putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Reminder Sound")
                                preferences.reminderSoundUri?.let {
                                    putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(it))
                                }
                            }
                            ringtoneLauncher.launch(intent)
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Pick Sound") }

                    OutlinedButton(
                        onClick = {
                            requestNotifIfNeededAndEnable(true) { onTestReminder() }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, null, modifier = Modifier.width(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Test Now")
                    }
                }
                SettingSwitchRow(
                    title = "Vibration",
                    checked = preferences.reminderVibrate,
                    onCheckedChange = { onUpdateReminder(null, null, null, null, null, false, it, null, null) }
                )
                Text("Snooze Duration: ${preferences.snoozeMinutes} min", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.snoozeMinutes.toFloat(),
                    onValueChange = { onUpdateReminder(null, null, null, null, null, false, null, it.roundToInt(), null) },
                    valueRange = 5f..60f
                )

                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Sensors, null, tint = BrandColors.Pink)
                    Spacer(Modifier.width(8.dp))
                    Text("Motion-Triggered Reminder", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                Surface(
                    color = BrandColors.Pink.copy(alpha = 0.10f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        "Uses the accelerometer during an explicit foreground monitoring session (with a visible ongoing notification) to detect phone pickup and nudge you to study. Automatically pauses during active study and respects cooldown. Disable anytime to save battery.",
                        modifier = Modifier.padding(10.dp),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                SettingSwitchRow(
                    title = "Enable Motion Reminder Session",
                    checked = preferences.motionReminderEnabled,
                    onCheckedChange = { enable ->
                        requestNotifIfNeededAndEnable(enable) {
                            onUpdateMotion(enable, null, null)
                        }
                    }
                )
                Text("Motion Sensitivity: ${(preferences.motionSensitivity * 100).roundToInt()}%", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.motionSensitivity,
                    onValueChange = { onUpdateMotion(null, it, null) },
                    valueRange = 0.1f..1.0f
                )
                Text("Cooldown: ${preferences.motionCooldownMinutes} min", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    value = preferences.motionCooldownMinutes.toFloat(),
                    onValueChange = { onUpdateMotion(null, null, it.roundToInt()) },
                    valueRange = 5f..120f
                )
            }
        }

        // 4. STORAGE, BACKUP & EXPORT
        item {
            SectionCard {
                Text("Storage, Backup & Export", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandColors.Green)
                Spacer(Modifier.height(8.dp))
                Text("PDFs: ${formatBytes(storageStats.pdfBytes)} • Thumbnails: ${formatBytes(storageStats.thumbnailBytes)}")
                Text("Extracted Images: ${formatBytes(storageStats.extractedImageBytes)} • Cache: ${formatBytes(storageStats.cacheBytes)}")
                Text("Total Local Storage: ${formatBytes(storageStats.totalBytes)}", fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = onBackupZip,
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = BrandColors.Purple)
                    ) {
                        Icon(Icons.Rounded.Backup, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Backup ZIP")
                    }
                    OutlinedButton(onClick = onRestoreZip, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Restore, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Restore ZIP")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.weight(1f)) { Text("Export CSV") }
                    OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) { Text("Export JSON") }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = onClearCache, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CleaningServices, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Render Cache")
                }
            }
        }

        // 5. GENERAL
        item {
            SectionCard {
                Text("General", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold, color = BrandColors.Cyan)
                Spacer(Modifier.height(8.dp))
                Text("Date Format", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("dd MMM yyyy", "MMM dd, yyyy", "yyyy-MM-dd").forEach { fmt ->
                        FilterChip(
                            selected = preferences.dateFormatPattern == fmt,
                            onClick = { onUpdateGeneral(null, fmt, null) },
                            label = { Text(fmt) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text("First Day of Week", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = preferences.firstDayOfWeek == 1,
                        onClick = { onUpdateGeneral(1, null, null) },
                        label = { Text("Monday") }
                    )
                    FilterChip(
                        selected = preferences.firstDayOfWeek == 7,
                        onClick = { onUpdateGeneral(7, null, null) },
                        label = { Text("Sunday") }
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { showPrivacyDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("Privacy Info")
                    }
                    OutlinedButton(onClick = { showAboutDialog = true }, modifier = Modifier.weight(1f)) {
                        Text("About App")
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SwipeDirectionPicker(
    label: String,
    current: ReviewRating,
    onSelect: (ReviewRating) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            ReviewRating.entries.forEach { r ->
                FilterChip(
                    selected = current == r,
                    onClick = { onSelect(r) },
                    label = { Text(r.label, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }
    }
}
