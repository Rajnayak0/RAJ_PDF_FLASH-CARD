package com.raj.pdfflashcards

import android.app.Application
import com.raj.pdfflashcards.data.backup.BackupManager
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.pdf.PdfImportEngine
import com.raj.pdfflashcards.data.preferences.SettingsDataStore
import com.raj.pdfflashcards.data.repository.FlashcardRepository
import com.raj.pdfflashcards.notifications.NotificationChannels
import com.raj.pdfflashcards.notifications.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class RajPdfFlashcardsApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val settingsDataStore: SettingsDataStore by lazy { SettingsDataStore(this) }
    val repository: FlashcardRepository by lazy { FlashcardRepository(this, database) }
    val pdfImportEngine: PdfImportEngine by lazy { PdfImportEngine(this, database) }
    val backupManager: BackupManager by lazy { BackupManager(this, database) }

    override fun onCreate() {
        super.onCreate()
        NotificationChannels.createAll(this)
        appScope.launch {
            AppDatabase.seedInitialData(database)
            val prefs = settingsDataStore.preferencesFlow.first()
            ReminderScheduler.scheduleFromPreferences(this@RajPdfFlashcardsApp, prefs)
        }
    }
}
