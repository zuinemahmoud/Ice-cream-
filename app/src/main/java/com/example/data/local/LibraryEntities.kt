package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "cached_surahs")
data class CachedSurahEntity(
    @PrimaryKey val number: Int,
    val arabicName: String,
    val transliteration: String,
    val frenchName: String,
    val revelationType: String,
    val ayahsCount: Int,
    val isDownloaded: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_ayahs",
    primaryKeys = ["surahNumber", "numberInSurah"],
    indices = [Index("surahNumber")]
)
data class CachedAyahEntity(
    val surahNumber: Int,
    val numberInSurah: Int,
    val globalNumber: Int,
    val arabicText: String,
    val frenchText: String,
    val englishText: String,
    val audioUrl: String
)

@Entity(
    tableName = "cached_hadiths",
    primaryKeys = ["collectionId", "hadithNumber"],
    indices = [Index("collectionId")]
)
data class CachedHadithEntity(
    val collectionId: String,
    val collectionTitle: String,
    val sectionNumber: Int,
    val hadithNumber: Int,
    val arabicText: String,
    val translatedText: String,
    val grade: String,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "library_books")
data class LibraryBookEntity(
    @PrimaryKey val id: String,
    val title: String,
    val author: String,
    val sourceLibrary: String, // SHAMELA, ARCHIVE, GUTENDEX, CUSTOM
    val language: String,
    val format: String, // TXT, HTML, PDF, WEB
    val remoteUrl: String,
    val localFilePath: String = "",
    val summary: String = "",
    val isDownloaded: Boolean = false,
    val sizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_items")
data class AudioItemEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String, // RADIO, PODCAST, HISTOIRE, CORAN_AUDIO
    val subtitle: String,
    val sourceName: String,
    val streamUrl: String,
    val localFilePath: String = "",
    val durationLabel: String = "",
    val isDownloaded: Boolean = false,
    val sizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
