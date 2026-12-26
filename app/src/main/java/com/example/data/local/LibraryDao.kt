package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LibraryDao {
    // Quran
    @Query("SELECT * FROM cached_surahs ORDER BY number ASC")
    fun observeSurahs(): Flow<List<CachedSurahEntity>>

    @Query("SELECT COUNT(*) FROM cached_surahs")
    suspend fun surahCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSurahs(surahs: List<CachedSurahEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSurah(surah: CachedSurahEntity)

    @Query("SELECT * FROM cached_ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
    fun observeAyahs(surahNumber: Int): Flow<List<CachedAyahEntity>>

    @Query("SELECT * FROM cached_ayahs WHERE surahNumber = :surahNumber ORDER BY numberInSurah ASC")
    suspend fun getAyahs(surahNumber: Int): List<CachedAyahEntity>

    @Query("SELECT DISTINCT surahNumber FROM cached_ayahs")
    suspend fun getDownloadedSurahNumbers(): List<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAyahs(ayahs: List<CachedAyahEntity>)

    // Hadith
    @Query("SELECT * FROM cached_hadiths WHERE collectionId = :collectionId ORDER BY hadithNumber ASC LIMIT 100")
    fun observeHadiths(collectionId: String): Flow<List<CachedHadithEntity>>

    @Query("SELECT * FROM cached_hadiths WHERE arabicText LIKE '%' || :query || '%' OR translatedText LIKE '%' || :query || '%' ORDER BY hadithNumber ASC LIMIT 40")
    suspend fun searchHadiths(query: String): List<CachedHadithEntity>

    @Query("SELECT COUNT(*) FROM cached_hadiths")
    suspend fun hadithCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHadiths(hadiths: List<CachedHadithEntity>)

    // Books
    @Query("SELECT * FROM library_books ORDER BY isDownloaded DESC, updatedAt DESC LIMIT 60")
    fun observeBooks(): Flow<List<LibraryBookEntity>>

    @Query("SELECT * FROM library_books WHERE isDownloaded = 1 ORDER BY updatedAt DESC")
    fun observeDownloadedBooks(): Flow<List<LibraryBookEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBook(book: LibraryBookEntity)

    @Query("DELETE FROM library_books WHERE id = :id")
    suspend fun deleteBook(id: String)

    // Audio (Radios, Podcasts, Stories, Quran Audio)
    @Query("SELECT * FROM audio_items ORDER BY isDownloaded DESC, updatedAt DESC LIMIT 120")
    fun observeAudioItems(): Flow<List<AudioItemEntity>>

    @Query("SELECT * FROM audio_items WHERE category = :category ORDER BY isDownloaded DESC, updatedAt DESC LIMIT 60")
    fun observeAudioByCategory(category: String): Flow<List<AudioItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioItems(items: List<AudioItemEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAudioItem(item: AudioItemEntity)

    @Query("DELETE FROM audio_items WHERE id = :id")
    suspend fun deleteAudioItem(id: String)
}
