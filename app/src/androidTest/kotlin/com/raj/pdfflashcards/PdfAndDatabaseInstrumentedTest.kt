package com.raj.pdfflashcards

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.pdf.PdfImportEngine
import com.raj.pdfflashcards.data.repository.FlashcardRepository
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.ImportConfig
import com.raj.pdfflashcards.domain.model.ImportanceLevel
import com.raj.pdfflashcards.domain.model.ReviewRating
import com.raj.pdfflashcards.domain.model.SchedulerAlgorithm
import com.raj.pdfflashcards.domain.model.StudyMode
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

@RunWith(AndroidJUnit4::class)
class PdfAndDatabaseInstrumentedTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var engine: PdfImportEngine
    private lateinit var repo: FlashcardRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        engine = PdfImportEngine(context, db)
        repo = FlashcardRepository(context, db)
    }

    @After
    fun teardown() {
        db.close()
    }

    private fun createSamplePdf(pages: Int, drawBitmapOnFirstPage: Boolean = false): File {
        val file = File(context.cacheDir, "test_${pages}p_${System.currentTimeMillis()}.pdf")
        val doc = PdfDocument()
        val textPaint = Paint().apply {
            color = Color.BLACK
            textSize = 24f
        }
        for (p in 1..pages) {
            val info = PdfDocument.PageInfo.Builder(595, 842, p).create()
            val page = doc.startPage(info)
            page.canvas.drawColor(Color.WHITE)
            page.canvas.drawText("RAJ PDF Flashcards Page $p formula E = mc^2", 40f, 80f, textPaint)
            if (drawBitmapOnFirstPage && p == 1) {
                val bmp = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.BLUE)
                page.canvas.drawBitmap(bmp, 60f, 140f, null)
                bmp.recycle()
            }
            doc.finishPage(page)
        }
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        return file
    }

    @Test
    fun test10PagePdfImportAndOrderingAndText() = runBlocking {
        val pdfFile = createSamplePdf(10, drawBitmapOnFirstPage = true)
        try {
            var resultDeckId = -1L
            var pagesCreated = 0
            engine.importPdf(
                uri = Uri.fromFile(pdfFile),
                config = ImportConfig(
                    pdfDisplayName = "sample10.pdf",
                    deckName = "Sample 10",
                    importance = ImportanceLevel.IMPORTANT,
                    runOcrOnScannedPages = false,
                    extractEmbeddedImages = true
                ),
                onComplete = { res ->
                    resultDeckId = res.deckId
                    pagesCreated = res.pageCardsCreated
                }
            ).collect()

            assertTrue(resultDeckId > 0)
            assertEquals(10, pagesCreated)

            val cards = db.flashcardDao().getCardsForDeck(resultDeckId)
            val pageCards = cards.filter { it.cardType == CardType.PDF_PAGE }
            assertEquals(10, pageCards.size)
            assertEquals((1..10).toList(), pageCards.map { it.sourcePageNumber })
            assertTrue(pageCards.all { File(it.imageFilePath).exists() })
            assertTrue(pageCards.first().extractedText.contains("Page 1"))
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun testLarge100PagePdfImport() = runBlocking {
        val pdfFile = createSamplePdf(100)
        try {
            var pagesCreated = 0
            var resultDeckId = -1L
            engine.importPdf(
                uri = Uri.fromFile(pdfFile),
                config = ImportConfig(
                    pdfDisplayName = "large_100p.pdf",
                    deckName = "Large 100p Deck",
                    runOcrOnScannedPages = false,
                    extractEmbeddedImages = false
                ),
                onComplete = { res ->
                    resultDeckId = res.deckId
                    pagesCreated = res.pageCardsCreated
                }
            ).collect()
            assertEquals(100, pagesCreated)
            val cards = db.flashcardDao().getCardsForDeck(resultDeckId)
            assertEquals(100, cards.size)
        } finally {
            pdfFile.delete()
        }
    }

    @Test
    fun testImportFiveImages() = runBlocking {
        val uris = (1..5).map { idx ->
            val f = File(context.cacheDir, "img_$idx.png")
            val bmp = Bitmap.createBitmap(100, 80, Bitmap.Config.ARGB_8888)
            Canvas(bmp).drawColor(Color.MAGENTA)
            FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
            bmp.recycle()
            Uri.fromFile(f)
        }
        val res = engine.importImages(
            uris = uris,
            config = ImportConfig(pdfDisplayName = "5 Images", deckName = "Diagrams")
        )
        assertEquals(5, res.imageCardsCreated)
        val cards = db.flashcardDao().getCardsForDeck(res.deckId)
        assertEquals(5, cards.size)
        assertTrue(cards.all { it.cardType == CardType.IMPORTED_IMAGE && File(it.imageFilePath).exists() })
    }

    @Test
    fun testSessionTrackingAndRepeatControlAndFilePersistence() = runBlocking {
        val dbName = "test_persist_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)
        var fileDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
            .allowMainThreadQueries()
            .build()
        val fileEngine = PdfImportEngine(context, fileDb)
        val fileRepo = FlashcardRepository(context, fileDb)

        val pdfFile = createSamplePdf(3)
        try {
            var deckId = -1L
            fileEngine.importPdf(
                uri = Uri.fromFile(pdfFile),
                config = ImportConfig(pdfDisplayName = "session.pdf", deckName = "Session Deck", runOcrOnScannedPages = false),
                onComplete = { deckId = it.deckId }
            ).collect()

            val card = fileDb.flashcardDao().getCardsForDeck(deckId).first()
            fileRepo.setExtraRepetitions(card.id, 3)
            val updatedCard = fileDb.flashcardDao().getCardById(card.id)!!
            assertEquals(3, updatedCard.extraRepetitionsRemaining)

            val sid = fileRepo.startStudySession(deckId, StudyMode.NORMAL)
            val (afterAgain, _) = fileRepo.submitReview(updatedCard, ReviewRating.AGAIN, SchedulerAlgorithm.FSRS, sid, 1200L, true)
            assertEquals(2, afterAgain.extraRepetitionsRemaining)
            fileRepo.submitReview(afterAgain, ReviewRating.GOOD, SchedulerAlgorithm.FSRS, sid, 900L, false)
            val finished = fileRepo.finishStudySession(sid, 1, 2, 1, 0, 1, 1, 1, 1)

            assertNotNull(finished)
            assertEquals(2, finished!!.cardsReviewed)
            assertTrue(finished.durationMs >= 1000L)

            // Close and reopen DB to verify persistence across restarts
            fileDb.close()
            fileDb = Room.databaseBuilder(context, AppDatabase::class.java, dbName)
                .allowMainThreadQueries()
                .build()
            val reopenedDecks = fileDb.deckDao().getActiveDecks()
            assertEquals(1, reopenedDecks.size)
            assertEquals("Session Deck", reopenedDecks.first().name)
            assertEquals(3, fileDb.flashcardDao().getCardsForDeck(deckId).size)
            assertEquals(2, fileDb.reviewDao().getTotalReviewCount())
            fileDb.close()
        } finally {
            pdfFile.delete()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun testScannedFullPageDoesNotCreateDuplicateExtractedImage() = runBlocking {
        com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context.applicationContext)
        val file = File(context.cacheDir, "scanned_vs_sub_${System.currentTimeMillis()}.pdf")
        val pdDoc = com.tom_roush.pdfbox.pdmodel.PDDocument()

        // Page 1: Full-page scanned image (595x842) -> should produce ONLY 1 PDF_PAGE card (no duplicate)
        val page1 = com.tom_roush.pdfbox.pdmodel.PDPage(
            com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4
        )
        pdDoc.addPage(page1)
        val fullScan = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
        Canvas(fullScan).drawColor(Color.LTGRAY)
        val fullImgObj = com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(pdDoc, fullScan)
        fullScan.recycle()
        com.tom_roush.pdfbox.pdmodel.PDPageContentStream(pdDoc, page1).use { cs ->
            cs.drawImage(fullImgObj, 0f, 0f, 595f, 842f)
        }

        // Page 2: Small embedded diagram (180x140) -> should produce 1 PDF_PAGE + 1 EXTRACTED_IMAGE card
        val page2 = com.tom_roush.pdfbox.pdmodel.PDPage(
            com.tom_roush.pdfbox.pdmodel.common.PDRectangle.A4
        )
        pdDoc.addPage(page2)
        val smallDiagram = Bitmap.createBitmap(180, 140, Bitmap.Config.ARGB_8888)
        val diagCanvas = Canvas(smallDiagram)
        diagCanvas.drawColor(Color.CYAN)
        val p = Paint().apply { color = Color.RED }
        diagCanvas.drawCircle(90f, 70f, 40f, p)
        val diagImgObj = com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory.createFromImage(pdDoc, smallDiagram)
        smallDiagram.recycle()
        com.tom_roush.pdfbox.pdmodel.PDPageContentStream(pdDoc, page2).use { cs ->
            cs.drawImage(diagImgObj, 100f, 400f, 180f, 140f)
        }

        pdDoc.save(file)
        pdDoc.close()

        try {
            var deckId = -1L
            engine.importPdf(
                uri = Uri.fromFile(file),
                config = ImportConfig(
                    pdfDisplayName = "scanned_test.pdf",
                    deckName = "NoDupDeck",
                    runOcrOnScannedPages = false,
                    extractEmbeddedImages = true
                ),
                onComplete = { deckId = it.deckId }
            ).collect()

            val cards = db.flashcardDao().getCardsForDeck(deckId)
            val pageCards = cards.filter { it.cardType == CardType.PDF_PAGE }
            val extractedCards = cards.filter { it.cardType == CardType.EXTRACTED_IMAGE }

            assertEquals(2, pageCards.size)
            assertEquals(0, extractedCards.count { it.sourcePageNumber == 1 })
            assertEquals(1, extractedCards.count { it.sourcePageNumber == 2 })
        } finally {
            file.delete()
        }
    }

    @Test
    fun testAddAndDeleteSingleAndMultipleCardsFromDeck() = runBlocking {
        val pdfFile = createSamplePdf(5)
        try {
            var deckId = -1L
            engine.importPdf(
                uri = Uri.fromFile(pdfFile),
                config = ImportConfig(pdfDisplayName = "deck5.pdf", deckName = "Editable Deck", runOcrOnScannedPages = false),
                onComplete = { deckId = it.deckId }
            ).collect()

            // Append 2 images directly into the same deck
            val imgUris = (1..2).map { i ->
                val f = File(context.cacheDir, "append_$i.png")
                val bmp = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
                Canvas(bmp).drawColor(Color.GREEN)
                FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 90, it) }
                bmp.recycle()
                Uri.fromFile(f)
            }
            engine.importImages(
                uris = imgUris,
                config = ImportConfig(
                    pdfDisplayName = "2 Images",
                    deckName = "Editable Deck",
                    existingDeckIdToAppend = deckId
                )
            )

            val allCards = db.flashcardDao().getCardsForDeck(deckId)
            assertEquals(7, allCards.size)

            // Delete 1 single card
            val firstId = allCards.first().id
            repo.deleteCardsFromDeck(listOf(firstId))
            assertEquals(6, db.flashcardDao().getCardsForDeck(deckId).size)

            // Delete 2 selected cards simultaneously
            val nextTwoIds = allCards.drop(1).take(2).map { it.id }
            repo.deleteCardsFromDeck(nextTwoIds)
            val remaining = db.flashcardDao().getCardsForDeck(deckId)
            assertEquals(4, remaining.size)
            assertTrue(remaining.none { it.id == firstId || it.id in nextTwoIds })
        } finally {
            pdfFile.delete()
        }
    }
}
