package com.example.data.local

data class CachedSurahEntity(
    val number: Int,
    val arabicName: String,
    val transliteration: String,
    val frenchName: String,
    val revelationType: String,
    val ayahsCount: Int,
    val isDownloaded: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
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

data class LibraryBookEntity(
    val id: String,
    val title: String,
    val author: String,
    val sourceLibrary: String,
    val language: String,
    val format: String,
    val remoteUrl: String,
    val localFilePath: String = "",
    val summary: String = "",
    val isDownloaded: Boolean = false,
    val sizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)

data class AudioItemEntity(
    val id: String,
    val title: String,
    val category: String,
    val subtitle: String,
    val sourceName: String,
    val streamUrl: String,
    val localFilePath: String = "",
    val durationLabel: String = "",
    val isDownloaded: Boolean = false,
    val sizeBytes: Long = 0L,
    val updatedAt: Long = System.currentTimeMillis()
)
