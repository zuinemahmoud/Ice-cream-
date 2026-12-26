package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProviderEntity::class,
        DiscoveredModelEntity::class,
        ConversationEntity::class,
        MessageEntity::class,
        AppPreferenceEntity::class,
        CachedSurahEntity::class,
        CachedAyahEntity::class,
        CachedHadithEntity::class,
        LibraryBookEntity::class,
        AudioItemEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class IceDatabase : RoomDatabase() {
    abstract fun providerDao(): ProviderDao
    abstract fun discoveredModelDao(): DiscoveredModelDao
    abstract fun conversationDao(): ConversationDao
    abstract fun messageDao(): MessageDao
    abstract fun preferenceDao(): PreferenceDao
    abstract fun libraryDao(): LibraryDao

    companion object {
        @Volatile
        private var INSTANCE: IceDatabase? = null

        fun getInstance(context: Context): IceDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    IceDatabase::class.java,
                    "ice_ai_hybrid.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
