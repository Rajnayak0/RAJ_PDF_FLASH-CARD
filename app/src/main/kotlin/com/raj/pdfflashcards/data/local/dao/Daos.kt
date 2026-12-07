package com.raj.pdfflashcards.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.raj.pdfflashcards.data.local.entity.AchievementEntity
import com.raj.pdfflashcards.data.local.entity.DailyPlanEntity
import com.raj.pdfflashcards.data.local.entity.DeckEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardEntity
import com.raj.pdfflashcards.data.local.entity.FlashcardTagCrossRef
import com.raj.pdfflashcards.data.local.entity.FlashcardWithTags
import com.raj.pdfflashcards.data.local.entity.ImageAssetEntity
import com.raj.pdfflashcards.data.local.entity.PdfDocumentEntity
import com.raj.pdfflashcards.data.local.entity.ReminderEntity
import com.raj.pdfflashcards.data.local.entity.ReviewHistoryEntity
import com.raj.pdfflashcards.data.local.entity.StudySessionEntity
import com.raj.pdfflashcards.data.local.entity.TagEntity
import com.raj.pdfflashcards.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DeckDao {
    @Query("SELECT * FROM decks ORDER BY isArchived ASC, updatedAt DESC")
    fun observeAllDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks WHERE isArchived = 0 ORDER BY updatedAt DESC")
    fun observeActiveDecks(): Flow<List<DeckEntity>>

    @Query("SELECT * FROM decks WHERE isArchived = 0 ORDER BY updatedAt DESC")
    suspend fun getActiveDecks(): List<DeckEntity>

    @Query("SELECT * FROM decks WHERE id = :deckId")
    suspend fun getDeckById(deckId: Long): DeckEntity?

    @Query("SELECT * FROM decks WHERE id = :deckId")
    fun observeDeckById(deckId: Long): Flow<DeckEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDeck(deck: DeckEntity): Long

    @Update
    suspend fun updateDeck(deck: DeckEntity)

    @Delete
    suspend fun deleteDeck(deck: DeckEntity)

    @Query("DELETE FROM decks WHERE id = :deckId")
    suspend fun deleteDeckById(deckId: Long)
}

@Dao
interface PdfDocumentDao {
    @Query("SELECT * FROM pdf_documents ORDER BY importedAt DESC")
    fun observeAllDocuments(): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM pdf_documents WHERE deckId = :deckId ORDER BY importedAt DESC")
    fun observeDocumentsForDeck(deckId: Long): Flow<List<PdfDocumentEntity>>

    @Query("SELECT * FROM pdf_documents WHERE deckId = :deckId")
    suspend fun getDocumentsForDeck(deckId: Long): List<PdfDocumentEntity>

    @Query("SELECT * FROM pdf_documents WHERE sha256Hash = :hash LIMIT 1")
    suspend fun findBySha256(hash: String): PdfDocumentEntity?

    @Query("SELECT * FROM pdf_documents WHERE id = :docId")
    suspend fun getById(docId: Long): PdfDocumentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(doc: PdfDocumentEntity): Long

    @Delete
    suspend fun delete(doc: PdfDocumentEntity)
}

@Dao
interface FlashcardDao {
    @Query("SELECT * FROM flashcards ORDER BY deckId, sourcePageNumber, id")
    fun observeAllFlashcards(): Flow<List<FlashcardEntity>>

    @Transaction
    @Query("SELECT * FROM flashcards ORDER BY deckId, sourcePageNumber, id")
    fun observeAllFlashcardsWithTags(): Flow<List<FlashcardWithTags>>

    @Transaction
    @Query("SELECT * FROM flashcards WHERE deckId = :deckId ORDER BY sourcePageNumber ASC, id ASC")
    fun observeDeckFlashcardsWithTags(deckId: Long): Flow<List<FlashcardWithTags>>

    @Query("SELECT * FROM flashcards WHERE deckId = :deckId ORDER BY sourcePageNumber ASC, id ASC")
    suspend fun getCardsForDeck(deckId: Long): List<FlashcardEntity>

    @Query("SELECT * FROM flashcards WHERE isSuspended = 0")
    suspend fun getAllActiveCards(): List<FlashcardEntity>

    @Transaction
    @Query("SELECT * FROM flashcards WHERE id = :cardId")
    suspend fun getCardWithTagsById(cardId: Long): FlashcardWithTags?

    @Query("SELECT * FROM flashcards WHERE id = :cardId")
    suspend fun getCardById(cardId: Long): FlashcardEntity?

    @Transaction
    @Query(
        """
        SELECT DISTINCT f.* FROM flashcards f
        LEFT JOIN flashcard_tag_cross_ref ft ON f.id = ft.flashcardId
        LEFT JOIN tags t ON ft.tagId = t.id
        WHERE f.sourceDocumentName LIKE '%' || :query || '%'
           OR f.extractedText LIKE '%' || :query || '%'
           OR f.ocrText LIKE '%' || :query || '%'
           OR f.personalNotes LIKE '%' || :query || '%'
           OR CAST(f.sourcePageNumber AS TEXT) = :query
           OR t.name LIKE '%' || :query || '%'
        ORDER BY f.sourcePageNumber ASC
        LIMIT 200
        """
    )
    suspend fun searchCards(query: String): List<FlashcardWithTags>

    @Query("SELECT * FROM flashcards WHERE isFormula = 1 ORDER BY deckId, sourcePageNumber")
    fun observeFormulaCards(): Flow<List<FlashcardEntity>>

    @Query("SELECT * FROM flashcards WHERE isBookmarked = 1 ORDER BY deckId, sourcePageNumber")
    fun observeBookmarkedCards(): Flow<List<FlashcardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCard(card: FlashcardEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCards(cards: List<FlashcardEntity>): List<Long>

    @Update
    suspend fun updateCard(card: FlashcardEntity)

    @Delete
    suspend fun deleteCard(card: FlashcardEntity)

    @Query("DELETE FROM flashcards WHERE id IN (:cardIds)")
    suspend fun deleteCardsByIds(cardIds: List<Long>)

    @Query("DELETE FROM flashcards WHERE sourceDocumentId = :docId")
    suspend fun deleteByDocumentId(docId: Long)
}

@Dao
interface ImageAssetDao {
    @Query("SELECT * FROM image_assets WHERE deckId = :deckId ORDER BY pageNumber, id")
    fun observeAssetsForDeck(deckId: Long): Flow<List<ImageAssetEntity>>

    @Query("SELECT * FROM image_assets")
    suspend fun getAllAssets(): List<ImageAssetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(assets: List<ImageAssetEntity>): List<Long>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(asset: ImageAssetEntity): Long
}

@Dao
interface TagDao {
    @Query("SELECT * FROM tags ORDER BY name ASC")
    fun observeAllTags(): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags ORDER BY name ASC")
    suspend fun getAllTags(): List<TagEntity>

    @Query("SELECT * FROM tags WHERE LOWER(name) = LOWER(:name) LIMIT 1")
    suspend fun getByName(name: String): TagEntity?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertTag(tag: TagEntity): Long

    @Update
    suspend fun updateTag(tag: TagEntity)

    @Delete
    suspend fun deleteTag(tag: TagEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTagToCard(crossRef: FlashcardTagCrossRef)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun attachTagsToCards(crossRefs: List<FlashcardTagCrossRef>)

    @Query("DELETE FROM flashcard_tag_cross_ref WHERE flashcardId = :cardId AND tagId = :tagId")
    suspend fun detachTagFromCard(cardId: Long, tagId: Long)

    @Query("SELECT * FROM flashcard_tag_cross_ref")
    fun observeAllCrossRefs(): Flow<List<FlashcardTagCrossRef>>

    @Query("SELECT * FROM flashcard_tag_cross_ref")
    suspend fun getAllCrossRefs(): List<FlashcardTagCrossRef>
}

@Dao
interface ReviewDao {
    @Query("SELECT * FROM review_history ORDER BY reviewedAt DESC")
    fun observeAllReviews(): Flow<List<ReviewHistoryEntity>>

    @Query("SELECT * FROM review_history WHERE reviewedAt >= :sinceMs ORDER BY reviewedAt DESC")
    fun observeReviewsSince(sinceMs: Long): Flow<List<ReviewHistoryEntity>>

    @Query("SELECT * FROM review_history WHERE reviewedAt >= :sinceMs")
    suspend fun getReviewsSince(sinceMs: Long): List<ReviewHistoryEntity>

    @Query("SELECT * FROM review_history WHERE flashcardId = :cardId ORDER BY reviewedAt DESC")
    fun observeReviewsForCard(cardId: Long): Flow<List<ReviewHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReview(review: ReviewHistoryEntity): Long

    @Query("DELETE FROM review_history WHERE id = :reviewId")
    suspend fun deleteReviewById(reviewId: Long)

    @Query("SELECT COUNT(*) FROM review_history")
    suspend fun getTotalReviewCount(): Int

    @Query("SELECT * FROM review_history ORDER BY reviewedAt ASC")
    suspend fun getAllReviewsAscending(): List<ReviewHistoryEntity>
}

@Dao
interface StudySessionDao {
    @Query("SELECT * FROM study_sessions ORDER BY startTimeMs DESC")
    fun observeAllSessions(): Flow<List<StudySessionEntity>>

    @Query("SELECT * FROM study_sessions ORDER BY startTimeMs DESC")
    suspend fun getAllSessions(): List<StudySessionEntity>

    @Query("SELECT * FROM study_sessions WHERE id = :sessionId")
    suspend fun getById(sessionId: Long): StudySessionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: StudySessionEntity): Long

    @Update
    suspend fun updateSession(session: StudySessionEntity)

    @Query("SELECT COALESCE(SUM(durationMs), 0) FROM study_sessions")
    suspend fun getTotalStudyMillis(): Long
}

@Dao
interface DailyPlanDao {
    @Query("SELECT * FROM daily_plans WHERE dateEpochDay = :epochDay")
    fun observePlan(epochDay: Long): Flow<DailyPlanEntity?>

    @Query("SELECT * FROM daily_plans WHERE dateEpochDay = :epochDay")
    suspend fun getPlan(epochDay: Long): DailyPlanEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPlan(plan: DailyPlanEntity)
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY id ASC")
    fun observeAllReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY id ASC LIMIT 1")
    suspend fun getPrimaryReminder(): ReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReminder(reminder: ReminderEntity): Long
}

@Dao
interface AchievementDao {
    @Query("SELECT * FROM achievements ORDER BY unlockedAt DESC, id ASC")
    fun observeAllAchievements(): Flow<List<AchievementEntity>>

    @Query("SELECT * FROM achievements")
    suspend fun getAllAchievements(): List<AchievementEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(items: List<AchievementEntity>)

    @Update
    suspend fun update(item: AchievementEntity)
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1")
    fun observeSettings(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1")
    suspend fun getSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(settings: UserSettingsEntity)
}
