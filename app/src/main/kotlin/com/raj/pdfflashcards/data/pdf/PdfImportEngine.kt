package com.raj.pdfflashcards.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.raj.pdfflashcards.data.local.AppDatabase
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.ImageAssetEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.domain.model.CardType
import com.raj.pdfflashcards.domain.model.DuplicateAction
import com.raj.pdfflashcards.domain.model.ImportConfig
import com.raj.pdfflashcards.domain.model.ImportPhase
import com.raj.pdfflashcards.domain.model.ImportProgress
import com.raj.pdfflashcards.domain.model.ImportResult
import com.raj.pdfflashcards.domain.model.MemorizationStatus
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.form.PDFormXObject
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

data class PdfInspectionInfo(
    val uri: Uri,
    val displayName: String,
    val sizeBytes: Long,
    val pageCount: Int,
    val sha256Hash: String,
    val duplicateDocument: PdfDocumentEntity?
)

class PdfImportEngine(
    private val context: Context,
    private val db: AppDatabase
) {
    private val pdfDir: File by lazy { File(context.filesDir, "pdfs").apply { mkdirs() } }
    private val thumbDir: File by lazy { File(context.filesDir, "thumbnails").apply { mkdirs() } }
    private val imageDir: File by lazy { File(context.filesDir, "extracted_images").apply { mkdirs() } }

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBoxInit() {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    suspend fun inspectPdfUri(uri: Uri): PdfInspectionInfo = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri)
        val tempFile = File(context.cacheDir, "inspect_${UUID.randomUUID()}.pdf")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            var totalBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(tempFile).use { output ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        output.write(buf, 0, read)
                        digest.update(buf, 0, read)
                        totalBytes += read
                    }
                }
            } ?: error("Unable to open PDF stream.")

            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            val pageCount = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { it.pageCount }
            }
            val duplicate = db.pdfDocumentDao().findBySha256(hash)
            PdfInspectionInfo(
                uri = uri,
                displayName = displayName,
                sizeBytes = totalBytes,
                pageCount = pageCount,
                sha256Hash = hash,
                duplicateDocument = duplicate
            )
        } finally {
            tempFile.delete()
        }
    }

    fun importPdf(
        uri: Uri,
        config: ImportConfig,
        duplicateAction: DuplicateAction = DuplicateAction.IMPORT_SEPARATE,
        existingDuplicateDoc: PdfDocumentEntity? = null,
        cancelFlag: AtomicBoolean = AtomicBoolean(false),
        onComplete: (ImportResult) -> Unit
    ): Flow<ImportProgress> = flow {
        val docKey = UUID.randomUUID().toString().take(12)
        val safeFileName = config.pdfDisplayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val destPdfFile = File(pdfDir, "${docKey}_$safeFileName")
        val docThumbDir = File(thumbDir, docKey).apply { mkdirs() }
        val docImageDir = File(imageDir, docKey).apply { mkdirs() }

        try {
            if (duplicateAction == DuplicateAction.SKIP && existingDuplicateDoc != null) {
                emit(
                    ImportProgress(
                        phase = ImportPhase.DONE,
                        fileName = config.pdfDisplayName,
                        currentPage = existingDuplicateDoc.pageCount,
                        totalPages = existingDuplicateDoc.pageCount
                    )
                )
                return@flow
            }

            emit(ImportProgress(phase = ImportPhase.PREPARING, fileName = config.pdfDisplayName))

            val digest = MessageDigest.getInstance("SHA-256")
            var fileSizeBytes = 0L
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destPdfFile).use { out ->
                    val buf = ByteArray(32 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        if (cancelFlag.get()) {
                            cleanupFiles(destPdfFile, docThumbDir, docImageDir)
                            emit(ImportProgress(phase = ImportPhase.CANCELLED, fileName = config.pdfDisplayName))
                            return@flow
                        }
                        val r = input.read(buf)
                        if (r <= 0) break
                        out.write(buf, 0, r)
                        digest.update(buf, 0, r)
                        fileSizeBytes += r
                    }
                }
            } ?: error("Cannot read selected PDF.")

            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }

            emit(ImportProgress(phase = ImportPhase.DETECTING_PAGES, fileName = config.pdfDisplayName))
            ensurePdfBoxInit()

            val pfd = ParcelFileDescriptor.open(destPdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val pageCount = renderer.pageCount
            if (pageCount <= 0) {
                renderer.close()
                pfd.close()
                error("PDF has 0 pages or is unreadable.")
            }

            val pdDoc: PDDocument? = runCatching {
                PDDocument.load(destPdfFile, MemoryUsageSetting.setupTempFileOnly())
            }.getOrNull()

            val stripper = if (pdDoc != null) PDFTextStripper() else null
            val pendingPageCards = mutableListOf<FlashcardEntity>()
            val pendingImageCards = mutableListOf<FlashcardEntity>()
            val pendingAssets = mutableListOf<ImageAssetEntity>()

            var extractedImagesTotal = 0
            var ocrPagesTotal = 0
            var coverThumbPath: String? = null

            val seenImageHashCounts = mutableMapOf<String, Int>()
            try {
                for (pageIndex in 0 until pageCount) {
                    currentCoroutineContext().ensureActive()
                    if (cancelFlag.get()) {
                        cleanupFiles(destPdfFile, docThumbDir, docImageDir)
                        emit(ImportProgress(phase = ImportPhase.CANCELLED, fileName = config.pdfDisplayName))
                        return@flow
                    }

                    val pageNum = pageIndex + 1
                    emit(
                        ImportProgress(
                            phase = ImportPhase.RENDERING_PAGES,
                            fileName = config.pdfDisplayName,
                            currentPage = pageNum,
                            totalPages = pageCount,
                            extractedImagesCount = extractedImagesTotal,
                            ocrPagesCount = ocrPagesTotal
                        )
                    )

                    // 1. Render page thumbnail preserving full page & exact aspect ratio
                    var aspectRatio = 0.707f
                    val thumbFile = File(docThumbDir, "page_${pageNum}.jpg")
                    var pageBitmapForOcr: Bitmap? = null

                    renderer.openPage(pageIndex).use { pdfPage ->
                        val pw = pdfPage.width.coerceAtLeast(1)
                        val ph = pdfPage.height.coerceAtLeast(1)
                        aspectRatio = pw.toFloat() / ph.toFloat()

                        val thumbWidth = 720
                        val thumbHeight = (thumbWidth / aspectRatio).toInt().coerceIn(180, 2800)
                        val thumbBmp = Bitmap.createBitmap(thumbWidth, thumbHeight, Bitmap.Config.ARGB_8888)
                        Canvas(thumbBmp).drawColor(Color.WHITE)
                        pdfPage.render(thumbBmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(thumbFile).use { fos ->
                            thumbBmp.compress(Bitmap.CompressFormat.JPEG, 88, fos)
                        }
                        if (coverThumbPath == null) coverThumbPath = thumbFile.absolutePath
                        thumbBmp.recycle()
                    }

                    // 2. Extract selectable text via PDFBox
                    var selectableText = ""
                    if (pdDoc != null && stripper != null) {
                        selectableText = runCatching {
                            stripper.startPage = pageNum
                            stripper.endPage = pageNum
                            stripper.getText(pdDoc).trim()
                        }.getOrDefault("")
                    }

                    // 3. Optional Offline OCR when selectable text is minimal (scanned page)
                    var ocrText = ""
                    var isOcr = false
                    if (config.runOcrOnScannedPages && selectableText.length < 25) {
                        emit(
                            ImportProgress(
                                phase = ImportPhase.RUNNING_OCR,
                                fileName = config.pdfDisplayName,
                                currentPage = pageNum,
                                totalPages = pageCount,
                                extractedImagesCount = extractedImagesTotal,
                                ocrPagesCount = ocrPagesTotal
                            )
                        )
                        pageBitmapForOcr = renderer.openPage(pageIndex).use { pdfPage ->
                            val ocrW = 1280
                            val ocrH = (ocrW / aspectRatio).toInt().coerceIn(240, 3200)
                            Bitmap.createBitmap(ocrW, ocrH, Bitmap.Config.ARGB_8888).also { bmp ->
                                Canvas(bmp).drawColor(Color.WHITE)
                                pdfPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            }
                        }
                        if (pageBitmapForOcr != null) {
                            val recognized = OcrProcessor.recognizeText(pageBitmapForOcr)
                            pageBitmapForOcr.recycle()
                            if (recognized.isNotBlank()) {
                                ocrText = recognized
                                isOcr = true
                                ocrPagesTotal++
                            }
                        }
                    }

                    val containsFormulaHint = detectFormulaHint(selectableText.ifBlank { ocrText })

                    pendingPageCards += FlashcardEntity(
                        deckId = 0L, // populated inside transaction
                        cardType = CardType.PDF_PAGE,
                        sourceDocumentId = null,
                        sourceDocumentName = config.pdfDisplayName,
                        sourcePageNumber = pageNum,
                        imageFilePath = thumbFile.absolutePath,
                        aspectRatio = aspectRatio,
                        extractedText = selectableText,
                        ocrText = ocrText,
                        isOcrGenerated = isOcr,
                        importance = config.importance,
                        targetDateEpochDay = config.targetDateEpochDay,
                        memorizationStatus = MemorizationStatus.NEW,
                        isFormula = containsFormulaHint
                    )

                    // 4. Extract embedded sub-images (skipping full-page scan/slide duplicates)
                    if (config.extractEmbeddedImages && pdDoc != null && pageIndex < pdDoc.numberOfPages) {
                        val pdPage = pdDoc.getPage(pageIndex)
                        val extractedFromPage = extractImagesFromPage(
                            pdPage = pdPage,
                            pageNum = pageNum,
                            pageAspectRatio = aspectRatio,
                            selectableTextLength = selectableText.length,
                            docImageDir = docImageDir,
                            pdfName = config.pdfDisplayName,
                            config = config,
                            seenImageHashCounts = seenImageHashCounts
                        )
                        if (extractedFromPage.isNotEmpty()) {
                            extractedImagesTotal += extractedFromPage.size
                            extractedFromPage.forEach { (card, asset) ->
                                pendingImageCards += card
                                pendingAssets += asset
                            }
                        }
                    }
                }
            } finally {
                pdDoc?.close()
                renderer.close()
                pfd.close()
            }

            emit(
                ImportProgress(
                    phase = ImportPhase.SAVING,
                    fileName = config.pdfDisplayName,
                    currentPage = pageCount,
                    totalPages = pageCount,
                    extractedImagesCount = extractedImagesTotal,
                    ocrPagesCount = ocrPagesTotal
                )
            )

            // 5. Save atomically inside Room transaction
            val result = db.withTransaction {
                if (duplicateAction == DuplicateAction.REPLACE && existingDuplicateDoc != null) {
                    db.flashcardDao().deleteByDocumentId(existingDuplicateDoc.id)
                    db.pdfDocumentDao().delete(existingDuplicateDoc)
                    runCatching { File(existingDuplicateDoc.filePath).delete() }
                }

                val targetDeckId = config.existingDeckIdToAppend ?: run {
                    db.deckDao().insertDeck(
                        DeckEntity(
                            name = config.deckName.ifBlank { config.pdfDisplayName.removeSuffix(".pdf") },
                            subject = config.subject,
                            coverImagePath = coverThumbPath,
                            importance = config.importance,
                            targetDateEpochDay = config.targetDateEpochDay,
                            dailyNewLimit = config.dailyNewLimit,
                            dailyMinutesTarget = config.dailyMinutesTarget,
                            notificationEnabled = config.notificationEnabled
                        )
                    )
                }

                val docId = db.pdfDocumentDao().insert(
                    PdfDocumentEntity(
                        deckId = targetDeckId,
                        fileName = config.pdfDisplayName,
                        filePath = destPdfFile.absolutePath,
                        sha256Hash = sha256,
                        pageCount = pageCount,
                        fileSizeBytes = fileSizeBytes
                    )
                )

                val allCardsToInsert = (pendingPageCards + pendingImageCards).map {
                    it.copy(deckId = targetDeckId, sourceDocumentId = docId)
                }
                val insertedIds = db.flashcardDao().insertCards(allCardsToInsert)

                // Save image assets linked to image cards
                val imageCardStartIdx = pendingPageCards.size
                val assetsWithIds = pendingAssets.mapIndexed { idx, asset ->
                    val cardId = insertedIds.getOrNull(imageCardStartIdx + idx)
                    asset.copy(deckId = targetDeckId, documentId = docId, flashcardId = cardId)
                }
                if (assetsWithIds.isNotEmpty()) {
                    db.imageAssetDao().insertAll(assetsWithIds)
                }

                // Attach user-selected tags + Formula tag where detected
                val tagIds = mutableListOf<Long>()
                for (tagName in config.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct()) {
                    val existing = db.tagDao().getByName(tagName)
                    val id = existing?.id ?: db.tagDao().insertTag(
                        TagEntity(name = tagName, colorHex = pickTagColor(tagName))
                    )
                    if (id > 0) tagIds += id
                }
                if (tagIds.isNotEmpty()) {
                    val refs = insertedIds.flatMap { cardId ->
                        tagIds.map { tagId -> FlashcardTagCrossRef(cardId, tagId) }
                    }
                    db.tagDao().attachTagsToCards(refs)
                }

                // Update "first_pdf" achievement
                val firstPdfAch = db.achievementDao().getAllAchievements().firstOrNull { it.achievementKey == "first_pdf" }
                if (firstPdfAch != null && firstPdfAch.unlockedAt == null) {
                    db.achievementDao().update(
                        firstPdfAch.copy(currentValue = 1, unlockedAt = System.currentTimeMillis())
                    )
                }

                ImportResult(
                    deckId = targetDeckId,
                    deckName = config.deckName,
                    pdfPages = pageCount,
                    pageCardsCreated = pendingPageCards.size,
                    imagesExtracted = pendingImageCards.size,
                    imageCardsCreated = pendingImageCards.size,
                    ocrPagesProcessed = ocrPagesTotal,
                    totalCardsCreated = insertedIds.size
                )
            }

            emit(
                ImportProgress(
                    phase = ImportPhase.DONE,
                    fileName = config.pdfDisplayName,
                    currentPage = pageCount,
                    totalPages = pageCount,
                    extractedImagesCount = extractedImagesTotal,
                    ocrPagesCount = ocrPagesTotal
                )
            )
            onComplete(result)
        } catch (t: Throwable) {
            cleanupFiles(destPdfFile, docThumbDir, docImageDir)
            emit(
                ImportProgress(
                    phase = ImportPhase.FAILED,
                    fileName = config.pdfDisplayName,
                    errorMessage = t.localizedMessage ?: "Failed to import PDF."
                )
            )
        }
    }.flowOn(Dispatchers.IO)

    suspend fun importImages(
        uris: List<Uri>,
        config: ImportConfig
    ): ImportResult = withContext(Dispatchers.IO) {
        val batchKey = UUID.randomUUID().toString().take(10)
        val destDir = File(imageDir, "imports_$batchKey").apply { mkdirs() }
        val cards = mutableListOf<FlashcardEntity>()
        val assets = mutableListOf<ImageAssetEntity>()
        var coverPath: String? = null

        uris.forEachIndexed { index, uri ->
            val name = resolveDisplayName(uri).ifBlank { "image_${index + 1}.jpg" }
            val safe = name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val outFile = File(destDir, "${index + 1}_$safe")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            if (outFile.exists() && outFile.length() > 0L) {
                val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(outFile.absolutePath, opts)
                val w = opts.outWidth.coerceAtLeast(1)
                val h = opts.outHeight.coerceAtLeast(1)
                val aspect = w.toFloat() / h.toFloat()
                if (coverPath == null) coverPath = outFile.absolutePath

                cards += FlashcardEntity(
                    deckId = 0L,
                    cardType = CardType.IMPORTED_IMAGE,
                    sourceDocumentName = name,
                    sourcePageNumber = index + 1,
                    imageFilePath = outFile.absolutePath,
                    aspectRatio = aspect,
                    importance = config.importance,
                    targetDateEpochDay = config.targetDateEpochDay,
                    memorizationStatus = MemorizationStatus.NEW
                )
                assets += ImageAssetEntity(
                    deckId = 0L,
                    pageNumber = index + 1,
                    filePath = outFile.absolutePath,
                    width = w,
                    height = h,
                    byteSize = outFile.length(),
                    assetType = "IMPORTED"
                )
            }
        }

        db.withTransaction {
            val deckId = config.existingDeckIdToAppend ?: db.deckDao().insertDeck(
                DeckEntity(
                    name = config.deckName.ifBlank { "Imported Images" },
                    subject = config.subject,
                    coverImagePath = coverPath,
                    importance = config.importance,
                    targetDateEpochDay = config.targetDateEpochDay,
                    dailyNewLimit = config.dailyNewLimit,
                    dailyMinutesTarget = config.dailyMinutesTarget,
                    notificationEnabled = config.notificationEnabled
                )
            )
            val cardIds = db.flashcardDao().insertCards(cards.map { it.copy(deckId = deckId) })
            val linkedAssets = assets.mapIndexed { idx, a ->
                a.copy(deckId = deckId, flashcardId = cardIds.getOrNull(idx))
            }
            if (linkedAssets.isNotEmpty()) db.imageAssetDao().insertAll(linkedAssets)

            val tagIds = config.tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().mapNotNull { t ->
                val existing = db.tagDao().getByName(t)
                val id = existing?.id ?: db.tagDao().insertTag(TagEntity(name = t, colorHex = pickTagColor(t)))
                id.takeIf { it > 0 }
            }
            if (tagIds.isNotEmpty()) {
                val refs = cardIds.flatMap { cid -> tagIds.map { tid -> FlashcardTagCrossRef(cid, tid) } }
                db.tagDao().attachTagsToCards(refs)
            }

            ImportResult(
                deckId = deckId,
                deckName = config.deckName,
                pdfPages = 0,
                pageCardsCreated = 0,
                imagesExtracted = cardIds.size,
                imageCardsCreated = cardIds.size,
                ocrPagesProcessed = 0,
                totalCardsCreated = cardIds.size
            )
        }
    }

    suspend fun createCroppedImageCard(
        sourceCard: FlashcardEntity,
        leftFrac: Float,
        topFrac: Float,
        rightFrac: Float,
        bottomFrac: Float,
        labelNote: String = ""
    ): FlashcardEntity? = withContext(Dispatchers.IO) {
        val docPath = sourceCard.sourceDocumentId?.let { db.pdfDocumentDao().getById(it)?.filePath }
        val sourceBitmap = if (docPath != null && sourceCard.cardType == CardType.PDF_PAGE) {
            PdfPageRenderCache.renderHighResPage(docPath, sourceCard.sourcePageNumber, 2000)
        } else {
            BitmapFactory.decodeFile(sourceCard.imageFilePath)
        } ?: return@withContext null

        val l = (leftFrac.coerceIn(0f, 0.95f) * sourceBitmap.width).toInt()
        val t = (topFrac.coerceIn(0f, 0.95f) * sourceBitmap.height).toInt()
        val r = (rightFrac.coerceIn(leftFrac + 0.05f, 1f) * sourceBitmap.width).toInt()
        val b = (bottomFrac.coerceIn(topFrac + 0.05f, 1f) * sourceBitmap.height).toInt()
        val cropW = (r - l).coerceAtLeast(24)
        val cropH = (b - t).coerceAtLeast(24)

        val cropped = Bitmap.createBitmap(sourceBitmap, l, t, cropW, cropH)
        val outDir = File(imageDir, "cropped").apply { mkdirs() }
        val outFile = File(outDir, "crop_${sourceCard.id}_${System.currentTimeMillis()}.png")
        FileOutputStream(outFile).use { fos -> cropped.compress(Bitmap.CompressFormat.PNG, 95, fos) }
        val aspect = cropped.width.toFloat() / cropped.height.toFloat().coerceAtLeast(1f)
        cropped.recycle()

        val newCard = FlashcardEntity(
            deckId = sourceCard.deckId,
            cardType = CardType.CROPPED_IMAGE,
            sourceDocumentId = sourceCard.sourceDocumentId,
            sourceDocumentName = sourceCard.sourceDocumentName,
            sourcePageNumber = sourceCard.sourcePageNumber,
            imageFilePath = outFile.absolutePath,
            aspectRatio = aspect,
            personalNotes = labelNote,
            importance = sourceCard.importance,
            targetDateEpochDay = sourceCard.targetDateEpochDay,
            memorizationStatus = MemorizationStatus.NEW
        )
        val id = db.flashcardDao().insertCard(newCard)
        db.imageAssetDao().insert(
            ImageAssetEntity(
                deckId = sourceCard.deckId,
                documentId = sourceCard.sourceDocumentId,
                flashcardId = id,
                pageNumber = sourceCard.sourcePageNumber,
                filePath = outFile.absolutePath,
                width = cropW,
                height = cropH,
                byteSize = outFile.length(),
                assetType = "CROPPED"
            )
        )
        newCard.copy(id = id)
    }

    private fun extractImagesFromPage(
        pdPage: PDPage,
        pageNum: Int,
        pageAspectRatio: Float,
        selectableTextLength: Int,
        docImageDir: File,
        pdfName: String,
        config: ImportConfig,
        seenImageHashCounts: MutableMap<String, Int>
    ): List<Pair<FlashcardEntity, ImageAssetEntity>> {
        val results = mutableListOf<Pair<FlashcardEntity, ImageAssetEntity>>()
        val resources = pdPage.resources ?: return results
        val candidates = mutableListOf<PDImageXObject>()

        fun collectCandidates(res: com.tom_roush.pdfbox.pdmodel.PDResources, depth: Int) {
            if (depth > 3) return
            val xNames = runCatching { res.xObjectNames }.getOrNull() ?: return
            for (name in xNames) {
                runCatching {
                    when {
                        res.isImageXObject(name) -> {
                            val pdImage = res.getXObject(name) as? PDImageXObject ?: return@runCatching
                            if (pdImage.width >= 48 && pdImage.height >= 48) {
                                candidates += pdImage
                            }
                        }
                        else -> {
                            val xObj = res.getXObject(name)
                            if (xObj is PDFormXObject && xObj.resources != null) {
                                collectCandidates(xObj.resources, depth + 1)
                            }
                        }
                    }
                }
            }
        }

        collectCandidates(resources, 0)
        if (candidates.isEmpty()) return results

        // If a page has a single image that matches the full page (scanned page / slide),
        // do NOT duplicate "PDF Page N" as a second "Extracted Image Page N" card.
        if (candidates.size == 1) {
            val sole = candidates.first()
            val soleAspect = sole.width.toFloat() / sole.height.toFloat().coerceAtLeast(1f)
            val aspectMatchesPage = kotlin.math.abs(soleAspect - pageAspectRatio) < 0.16f
            val isFullPageRaster = sole.width >= 380 && sole.height >= 480 && aspectMatchesPage
            if (isFullPageRaster) {
                return results
            }
        }

        var imgCounter = 0
        val hashesOnThisPage = mutableSetOf<String>()

        for (pdImage in candidates) {
            runCatching {
                val imgAspect = pdImage.width.toFloat() / pdImage.height.toFloat().coerceAtLeast(1f)
                // Skip full-page background scans/watermarks even when overlay annotations exist
                if (pdImage.width >= 500 && pdImage.height >= 600 &&
                    kotlin.math.abs(imgAspect - pageAspectRatio) < 0.14f
                ) {
                    return@runCatching
                }

                imgCounter++
                val suffix = pdImage.suffix?.lowercase() ?: "png"
                val ext = if (suffix == "jpg" || suffix == "jpeg") "jpg" else "png"
                val outFile = File(docImageDir, "page_${pageNum}_img_${imgCounter}.$ext")

                val saved = savePdImage(pdImage, outFile, ext)
                if (saved && outFile.length() > 1024L) {
                    val fileHash = sha256File(outFile)
                    val totalOccurrences = (seenImageHashCounts[fileHash] ?: 0) + 1
                    seenImageHashCounts[fileHash] = totalOccurrences

                    // Deduplicate identical images on the same page, and skip repeated headers/watermarks (>= 3 pages)
                    if (!hashesOnThisPage.add(fileHash) || totalOccurrences >= 3) {
                        outFile.delete()
                        return@runCatching
                    }

                    val card = FlashcardEntity(
                        deckId = 0L,
                        cardType = CardType.EXTRACTED_IMAGE,
                        sourceDocumentName = "$pdfName (p.$pageNum img $imgCounter)",
                        sourcePageNumber = pageNum,
                        imageFilePath = outFile.absolutePath,
                        aspectRatio = imgAspect,
                        importance = config.importance,
                        targetDateEpochDay = config.targetDateEpochDay,
                        memorizationStatus = MemorizationStatus.NEW
                    )
                    val asset = ImageAssetEntity(
                        deckId = 0L,
                        pageNumber = pageNum,
                        filePath = outFile.absolutePath,
                        width = pdImage.width,
                        height = pdImage.height,
                        byteSize = outFile.length(),
                        assetType = "EXTRACTED"
                    )
                    results += card to asset
                } else {
                    outFile.delete()
                }
            }
        }

        return results
    }

    private fun sha256File(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(16 * 1024)
            while (true) {
                val r = input.read(buf)
                if (r <= 0) break
                digest.update(buf, 0, r)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun savePdImage(pdImage: PDImageXObject, outFile: File, ext: String): Boolean {
        return runCatching {
            val filters = pdImage.cosObject.getCOSName(COSName.FILTER)
            if (ext == "jpg" && filters == COSName.DCT_DECODE) {
                pdImage.createInputStream().use { input ->
                    FileOutputStream(outFile).use { output -> input.copyTo(output) }
                }
                true
            } else {
                val bmp = pdImage.image ?: return false
                FileOutputStream(outFile).use { fos ->
                    bmp.compress(Bitmap.CompressFormat.PNG, 95, fos)
                }
                bmp.recycle()
                true
            }
        }.getOrDefault(false)
    }

    fun resolveDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) return cursor.getString(idx) ?: "Document.pdf"
                }
            }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "Document.pdf"
    }

    private fun detectFormulaHint(text: String): Boolean {
        if (text.isBlank()) return false
        val symbols = listOf("=", "∑", "∫", "√", "π", "θ", "λ", "Δ", "∂", "∞", "≈", "≤", "≥", "≠", "→", "∀", "∃")
        return symbols.count { text.contains(it) } >= 2
    }

    private fun pickTagColor(name: String): Long {
        val palette = listOf(0xFF7657F6, 0xFF3887FF, 0xFF20C8D7, 0xFFFF65A5, 0xFFFF9D45, 0xFF37C98B)
        val idx = (name.hashCode() and Int.MAX_VALUE) % palette.size
        return palette[idx]
    }

    private fun cleanupFiles(pdfFile: File, thumbDir: File, imgDir: File) {
        runCatching { pdfFile.delete() }
        runCatching { thumbDir.deleteRecursively() }
        runCatching { imgDir.deleteRecursively() }
    }
}
