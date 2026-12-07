package com.raj.pdfflashcards.data.backup

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.ImageAssetEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.ReminderEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.data.local.entity.StudySessionEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

@Serializable
data class BackupManifest(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val decks: List<DeckEntity>,
    val documents: List<PdfDocumentEntity>,
    val flashcards: List<FlashcardEntity>,
    val imageAssets: List<ImageAssetEntity>,
    val tags: List<TagEntity>,
    val crossRefs: List<FlashcardTagCrossRef>,
    val reviews: List<ReviewHistoryEntity>,
    val sessions: List<StudySessionEntity>,
    val reminders: List<ReminderEntity>,
    val achievements: List<AchievementEntity>
)

class BackupManager(
    private val context: Context,
    private val db: AppDatabase
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    suspend fun exportFullBackupZip(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = buildManifest()
            val manifestBytes = json.encodeToString(manifest).toByteArray(Charsets.UTF_8)

            context.contentResolver.openOutputStream(targetUri)?.use { os ->
                ZipOutputStream(BufferedOutputStream(os)).use { zos ->
                    zos.putNextEntry(ZipEntry("backup_manifest.json"))
                    zos.write(manifestBytes)
                    zos.closeEntry()

                    var filesAdded = 0
                    val dirs = listOf("pdfs", "thumbnails", "extracted_images")
                    for (dirName in dirs) {
                        val root = File(context.filesDir, dirName)
                        if (!root.exists()) continue
                        root.walkTopDown().filter { it.isFile }.forEach { file ->
                            val rel = file.relativeTo(context.filesDir).invariantSeparatorsPath
                            zos.putNextEntry(ZipEntry("files/$rel"))
                            FileInputStream(file).use { fis -> fis.copyTo(zos) }
                            zos.closeEntry()
                            filesAdded++
                        }
                    }
                    manifest.flashcards.size
                }
            } ?: error("Cannot open destination URI for backup")
        }
    }

    suspend fun restoreFullBackupZip(sourceUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var manifest: BackupManifest? = null
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                ZipInputStream(BufferedInputStream(input)).use { zis ->
                    while (true) {
                        val entry = zis.nextEntry ?: break
                        if (entry.name == "backup_manifest.json") {
                            val bytes = zis.readBytes()
                            manifest = json.decodeFromString<BackupManifest>(String(bytes, Charsets.UTF_8))
                        } else if (entry.name.startsWith("files/") && !entry.isDirectory) {
                            val rel = entry.name.removePrefix("files/")
                            val outFile = File(context.filesDir, rel)
                            if (outFile.canonicalPath.startsWith(context.filesDir.canonicalPath)) {
                                outFile.parentFile?.mkdirs()
                                FileOutputStream(outFile).use { fos -> zis.copyTo(fos) }
                            }
                        }
                        zis.closeEntry()
                    }
                }
            } ?: error("Cannot open backup file")

            val loaded = manifest ?: error("Invalid backup: missing backup_manifest.json")
            val filesRoot = context.filesDir.absolutePath

            fun remapPath(oldPath: String): String {
                val markers = listOf("/pdfs/", "/thumbnails/", "/extracted_images/")
                for (m in markers) {
                    val idx = oldPath.replace('\\', '/').indexOf(m)
                    if (idx >= 0) {
                        return filesRoot + oldPath.replace('\\', '/').substring(idx)
                    }
                }
                return oldPath
            }

            db.withTransaction {
                loaded.decks.forEach {
                    db.deckDao().insertDeck(it.copy(coverImagePath = it.coverImagePath?.let(::remapPath)))
                }
                loaded.documents.forEach {
                    db.pdfDocumentDao().insert(it.copy(filePath = remapPath(it.filePath)))
                }
                db.flashcardDao().insertCards(
                    loaded.flashcards.map { it.copy(imageFilePath = remapPath(it.imageFilePath)) }
                )
                db.imageAssetDao().insertAll(
                    loaded.imageAssets.map { it.copy(filePath = remapPath(it.filePath)) }
                )
                loaded.tags.forEach { db.tagDao().insertTag(it) }
                db.tagDao().attachTagsToCards(loaded.crossRefs)
                loaded.reviews.forEach { db.reviewDao().insertReview(it) }
                loaded.sessions.forEach { db.studySessionDao().insertSession(it) }
                loaded.reminders.forEach { db.reminderDao().upsertReminder(it) }
                db.achievementDao().insertAll(loaded.achievements)
            }
            loaded.flashcards.size
        }
    }

    suspend fun exportCardsCsv(targetUri: Uri, deckId: Long? = null): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val cards = if (deckId != null) {
                db.flashcardDao().getCardsForDeck(deckId)
            } else {
                db.flashcardDao().observeAllFlashcards().first()
            }
            context.contentResolver.openOutputStream(targetUri)?.use { os ->
                os.bufferedWriter().use { writer ->
                    writer.write("id,deckId,cardType,sourceDocument,pageNumber,importance,status,reviewCount,forgottenCount,intervalDays,notes,extractedText\n")
                    for (c in cards) {
                        val safeNotes = c.personalNotes.replace("\"", "\"\"").replace('\n', ' ')
                        val safeText = (c.extractedText.ifBlank { c.ocrText }).take(300).replace("\"", "\"\"").replace('\n', ' ')
                        val safeDoc = c.sourceDocumentName.replace("\"", "\"\"")
                        writer.write("${c.id},${c.deckId},${c.cardType.name},\"$safeDoc\",${c.sourcePageNumber},${c.importance.name},${c.memorizationStatus.name},${c.reviewCount},${c.forgottenCount},${c.intervalDays},\"$safeNotes\",\"$safeText\"\n")
                    }
                }
            } ?: error("Cannot write CSV")
            cards.size
        }
    }

    suspend fun exportStudyHistoryJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val manifest = buildManifest()
            val payload = json.encodeToString(manifest)
            context.contentResolver.openOutputStream(targetUri)?.use { os ->
                os.write(payload.toByteArray(Charsets.UTF_8))
            } ?: error("Cannot write JSON")
            manifest.reviews.size
        }
    }

    private suspend fun buildManifest(): BackupManifest {
        return BackupManifest(
            decks = db.deckDao().observeAllDecks().first(),
            documents = db.pdfDocumentDao().observeAllDocuments().first(),
            flashcards = db.flashcardDao().observeAllFlashcards().first(),
            imageAssets = db.imageAssetDao().getAllAssets(),
            tags = db.tagDao().getAllTags(),
            crossRefs = db.tagDao().getAllCrossRefs(),
            reviews = db.reviewDao().getAllReviewsAscending(),
            sessions = db.studySessionDao().getAllSessions(),
            reminders = db.reminderDao().observeAllReminders().first(),
            achievements = db.achievementDao().getAllAchievements()
        )
    }
}
