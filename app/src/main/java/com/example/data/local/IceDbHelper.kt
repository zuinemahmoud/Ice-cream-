package com.example.data.local

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Pure Android SDK SQLiteOpenHelper (API 14+) replacing Room to run cleanly on
 * Android 4.0.1–4.0.4 (500 MB RAM tablets) with minimal APK & memory footprint.
 */
internal inline fun <T> Cursor.useCompat(block: (Cursor) -> T): T {
    return try {
        block(this)
    } finally {
        try {
            close()
        } catch (_: Throwable) {
        }
    }
}
class IceDbHelper private constructor(
    context: Context,
    dbName: String?
) : SQLiteOpenHelper(context.applicationContext, dbName, null, DB_VERSION) {

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        if (!db.isReadOnly) {
            db.execSQL("PRAGMA foreign_keys=ON;")
        }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS providers (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                type TEXT NOT NULL,
                baseUrl TEXT NOT NULL,
                apiKey TEXT NOT NULL,
                modelId TEXT NOT NULL,
                apiFormat TEXT NOT NULL,
                customHeadersJson TEXT NOT NULL,
                timeoutSeconds INTEGER NOT NULL,
                maxOutputTokens INTEGER NOT NULL,
                contextLimitTokens INTEGER NOT NULL,
                enabled INTEGER NOT NULL,
                priority INTEGER NOT NULL,
                lastVerifiedAt INTEGER NOT NULL,
                lastVerifiedModel TEXT NOT NULL,
                lastStatus TEXT NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS discovered_models (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                providerId INTEGER NOT NULL,
                modelId TEXT NOT NULL,
                displayName TEXT NOT NULL,
                source TEXT NOT NULL,
                isVerified INTEGER NOT NULL,
                lastLatencyMs INTEGER NOT NULL,
                lastError TEXT NOT NULL,
                updatedAt INTEGER NOT NULL,
                FOREIGN KEY(providerId) REFERENCES providers(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_models_provider ON discovered_models(providerId)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_models_unique ON discovered_models(providerId, modelId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS conversations (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                moduleType TEXT NOT NULL,
                systemPrompt TEXT NOT NULL,
                lastEngineUsed TEXT NOT NULL,
                messageCount INTEGER NOT NULL,
                createdAt INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS messages (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                conversationId INTEGER NOT NULL,
                role TEXT NOT NULL,
                content TEXT NOT NULL,
                engineSource TEXT NOT NULL,
                providerName TEXT NOT NULL,
                modelUsed TEXT NOT NULL,
                latencyMs INTEGER NOT NULL,
                isError INTEGER NOT NULL,
                timestamp INTEGER NOT NULL,
                FOREIGN KEY(conversationId) REFERENCES conversations(id) ON DELETE CASCADE
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_conv ON messages(conversationId)")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_messages_ts ON messages(timestamp)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS app_preferences (
                pref_key TEXT PRIMARY KEY,
                pref_value TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_surahs (
                number INTEGER PRIMARY KEY,
                arabicName TEXT NOT NULL,
                transliteration TEXT NOT NULL,
                frenchName TEXT NOT NULL,
                revelationType TEXT NOT NULL,
                ayahsCount INTEGER NOT NULL,
                isDownloaded INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_ayahs (
                surahNumber INTEGER NOT NULL,
                numberInSurah INTEGER NOT NULL,
                globalNumber INTEGER NOT NULL,
                arabicText TEXT NOT NULL,
                frenchText TEXT NOT NULL,
                englishText TEXT NOT NULL,
                audioUrl TEXT NOT NULL,
                PRIMARY KEY(surahNumber, numberInSurah)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_ayahs_surah ON cached_ayahs(surahNumber)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS cached_hadiths (
                collectionId TEXT NOT NULL,
                collectionTitle TEXT NOT NULL,
                sectionNumber INTEGER NOT NULL,
                hadithNumber INTEGER NOT NULL,
                arabicText TEXT NOT NULL,
                translatedText TEXT NOT NULL,
                grade TEXT NOT NULL,
                updatedAt INTEGER NOT NULL,
                PRIMARY KEY(collectionId, hadithNumber)
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_hadiths_col ON cached_hadiths(collectionId)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS library_books (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                author TEXT NOT NULL,
                sourceLibrary TEXT NOT NULL,
                language TEXT NOT NULL,
                format TEXT NOT NULL,
                remoteUrl TEXT NOT NULL,
                localFilePath TEXT NOT NULL,
                summary TEXT NOT NULL,
                isDownloaded INTEGER NOT NULL,
                sizeBytes INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS audio_items (
                id TEXT PRIMARY KEY,
                title TEXT NOT NULL,
                category TEXT NOT NULL,
                subtitle TEXT NOT NULL,
                sourceName TEXT NOT NULL,
                streamUrl TEXT NOT NULL,
                localFilePath TEXT NOT NULL,
                durationLabel TEXT NOT NULL,
                isDownloaded INTEGER NOT NULL,
                sizeBytes INTEGER NOT NULL,
                updatedAt INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        onCreate(db)
    }

    // --- Providers ---
    @Synchronized
    fun providerCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM providers", null).useCompat { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun getAllProviders(): List<ProviderEntity> {
        val out = mutableListOf<ProviderEntity>()
        readableDatabase.rawQuery("SELECT * FROM providers ORDER BY priority ASC, id ASC", null).useCompat { c ->
            while (c.moveToNext()) out.add(readProvider(c))
        }
        return out
    }

    @Synchronized
    fun getProviderById(id: Long): ProviderEntity? {
        readableDatabase.rawQuery("SELECT * FROM providers WHERE id = ?", arrayOf(id.toString())).useCompat { c ->
            return if (c.moveToFirst()) readProvider(c) else null
        }
    }

    @Synchronized
    fun insertProvider(p: ProviderEntity): Long {
        val cv = providerValues(p)
        return writableDatabase.insertOrThrow("providers", null, cv)
    }

    @Synchronized
    fun updateProvider(p: ProviderEntity) {
        val cv = providerValues(p)
        writableDatabase.update("providers", cv, "id = ?", arrayOf(p.id.toString()))
    }

    @Synchronized
    fun deleteProvider(id: Long) {
        writableDatabase.delete("providers", "id = ?", arrayOf(id.toString()))
    }

    // --- Discovered Models ---
    @Synchronized
    fun getAllModels(): List<DiscoveredModelEntity> {
        val out = mutableListOf<DiscoveredModelEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM discovered_models ORDER BY isVerified DESC, displayName ASC",
            null
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readModel(c))
        }
        return out
    }

    @Synchronized
    fun clearUnverifiedAutoModels(providerId: Long) {
        writableDatabase.delete(
            "discovered_models",
            "providerId = ? AND source != 'MANUAL' AND isVerified = 0",
            arrayOf(providerId.toString())
        )
    }

    @Synchronized
    fun upsertModels(models: List<DiscoveredModelEntity>) {
        if (models.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            models.forEach { m ->
                upsertModelInternal(db, m)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun upsertModel(model: DiscoveredModelEntity) {
        upsertModelInternal(writableDatabase, model)
    }

    private fun upsertModelInternal(db: SQLiteDatabase, m: DiscoveredModelEntity) {
        val cv = ContentValues().apply {
            put("providerId", m.providerId)
            put("modelId", m.modelId)
            put("displayName", m.displayName)
            put("source", m.source)
            put("isVerified", if (m.isVerified) 1 else 0)
            put("lastLatencyMs", m.lastLatencyMs)
            put("lastError", m.lastError)
            put("updatedAt", m.updatedAt)
        }
        db.insertWithOnConflict("discovered_models", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun updateModelVerification(
        providerId: Long,
        modelId: String,
        verified: Boolean,
        latencyMs: Long,
        error: String,
        updatedAt: Long
    ) {
        val cv = ContentValues().apply {
            put("isVerified", if (verified) 1 else 0)
            put("lastLatencyMs", latencyMs)
            put("lastError", error)
            put("updatedAt", updatedAt)
        }
        writableDatabase.update(
            "discovered_models",
            cv,
            "providerId = ? AND modelId = ?",
            arrayOf(providerId.toString(), modelId)
        )
    }

    // --- Conversations & Messages ---
    @Synchronized
    fun conversationCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM conversations", null).useCompat { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun getConversationsPage(limit: Int, offset: Int): List<ConversationEntity> {
        val out = mutableListOf<ConversationEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM conversations ORDER BY updatedAt DESC LIMIT ? OFFSET ?",
            arrayOf(limit.toString(), offset.toString())
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readConversation(c))
        }
        return out
    }

    @Synchronized
    fun searchConversations(query: String): List<ConversationEntity> {
        val out = mutableListOf<ConversationEntity>()
        val like = "%$query%"
        readableDatabase.rawQuery(
            """
            SELECT DISTINCT c.* FROM conversations c
            LEFT JOIN messages m ON c.id = m.conversationId
            WHERE c.title LIKE ? OR m.content LIKE ?
            ORDER BY c.updatedAt DESC LIMIT 40
            """.trimIndent(),
            arrayOf(like, like)
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readConversation(c))
        }
        return out
    }

    @Synchronized
    fun getConversationById(id: Long): ConversationEntity? {
        readableDatabase.rawQuery("SELECT * FROM conversations WHERE id = ?", arrayOf(id.toString())).useCompat { c ->
            return if (c.moveToFirst()) readConversation(c) else null
        }
    }

    @Synchronized
    fun insertConversation(conv: ConversationEntity): Long {
        val cv = conversationValues(conv)
        return writableDatabase.insertOrThrow("conversations", null, cv)
    }

    @Synchronized
    fun updateConversation(conv: ConversationEntity) {
        writableDatabase.update("conversations", conversationValues(conv), "id = ?", arrayOf(conv.id.toString()))
    }

    @Synchronized
    fun deleteConversationById(id: Long) {
        writableDatabase.delete("conversations", "id = ?", arrayOf(id.toString()))
    }

    @Synchronized
    fun deleteAllConversations() {
        writableDatabase.delete("conversations", null, null)
    }

    @Synchronized
    fun getMessagesForConversation(conversationId: Long, limit: Int): List<MessageEntity> {
        val out = mutableListOf<MessageEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM (SELECT * FROM messages WHERE conversationId = ? ORDER BY timestamp DESC LIMIT ?) ORDER BY timestamp ASC",
            arrayOf(conversationId.toString(), limit.toString())
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readMessage(c))
        }
        return out
    }

    @Synchronized
    fun getRecentMessagesDesc(conversationId: Long, limit: Int): List<MessageEntity> {
        val out = mutableListOf<MessageEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM messages WHERE conversationId = ? ORDER BY timestamp DESC LIMIT ?",
            arrayOf(conversationId.toString(), limit.toString())
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readMessage(c))
        }
        return out
    }

    @Synchronized
    fun insertMessage(m: MessageEntity): Long {
        val cv = ContentValues().apply {
            put("conversationId", m.conversationId)
            put("role", m.role)
            put("content", m.content)
            put("engineSource", m.engineSource)
            put("providerName", m.providerName)
            put("modelUsed", m.modelUsed)
            put("latencyMs", m.latencyMs)
            put("isError", if (m.isError) 1 else 0)
            put("timestamp", m.timestamp)
        }
        return writableDatabase.insertOrThrow("messages", null, cv)
    }

    @Synchronized
    fun searchMessageContent(query: String): List<MessageEntity> {
        val out = mutableListOf<MessageEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM messages WHERE content LIKE ? ORDER BY timestamp DESC LIMIT 25",
            arrayOf("%$query%")
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readMessage(c))
        }
        return out
    }

    // --- Preferences ---
    @Synchronized
    fun getAllPreferences(): List<AppPreferenceEntity> {
        val out = mutableListOf<AppPreferenceEntity>()
        readableDatabase.rawQuery("SELECT pref_key, pref_value FROM app_preferences", null).useCompat { c ->
            while (c.moveToNext()) {
                out.add(AppPreferenceEntity(c.getString(0), c.getString(1)))
            }
        }
        return out
    }

    @Synchronized
    fun getPreference(key: String): String? {
        readableDatabase.rawQuery("SELECT pref_value FROM app_preferences WHERE pref_key = ?", arrayOf(key)).useCompat { c ->
            return if (c.moveToFirst()) c.getString(0) else null
        }
    }

    @Synchronized
    fun setPreference(key: String, value: String) {
        val cv = ContentValues().apply {
            put("pref_key", key)
            put("pref_value", value)
        }
        writableDatabase.insertWithOnConflict("app_preferences", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // --- Quran & Hadith ---
    @Synchronized
    fun surahCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM cached_surahs", null).useCompat { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun getAllSurahs(): List<CachedSurahEntity> {
        val out = mutableListOf<CachedSurahEntity>()
        readableDatabase.rawQuery("SELECT * FROM cached_surahs ORDER BY number ASC", null).useCompat { c ->
            while (c.moveToNext()) {
                out.add(
                    CachedSurahEntity(
                        number = c.getInt(c.getColumnIndexOrThrow("number")),
                        arabicName = c.getString(c.getColumnIndexOrThrow("arabicName")),
                        transliteration = c.getString(c.getColumnIndexOrThrow("transliteration")),
                        frenchName = c.getString(c.getColumnIndexOrThrow("frenchName")),
                        revelationType = c.getString(c.getColumnIndexOrThrow("revelationType")),
                        ayahsCount = c.getInt(c.getColumnIndexOrThrow("ayahsCount")),
                        isDownloaded = c.getInt(c.getColumnIndexOrThrow("isDownloaded")) == 1,
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun getDownloadedSurahNumbers(): List<Int> {
        val out = mutableListOf<Int>()
        readableDatabase.rawQuery("SELECT number FROM cached_surahs WHERE isDownloaded = 1", null).useCompat { c ->
            while (c.moveToNext()) out.add(c.getInt(0))
        }
        return out
    }

    @Synchronized
    fun upsertSurahs(list: List<CachedSurahEntity>) {
        if (list.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            list.forEach { upsertSurahInternal(db, it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun upsertSurah(s: CachedSurahEntity) {
        upsertSurahInternal(writableDatabase, s)
    }

    private fun upsertSurahInternal(db: SQLiteDatabase, s: CachedSurahEntity) {
        val cv = ContentValues().apply {
            put("number", s.number)
            put("arabicName", s.arabicName)
            put("transliteration", s.transliteration)
            put("frenchName", s.frenchName)
            put("revelationType", s.revelationType)
            put("ayahsCount", s.ayahsCount)
            put("isDownloaded", if (s.isDownloaded) 1 else 0)
            put("updatedAt", s.updatedAt)
        }
        db.insertWithOnConflict("cached_surahs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun getAyahsForSurah(surahNumber: Int): List<CachedAyahEntity> {
        val out = mutableListOf<CachedAyahEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM cached_ayahs WHERE surahNumber = ? ORDER BY numberInSurah ASC",
            arrayOf(surahNumber.toString())
        ).useCompat { c ->
            while (c.moveToNext()) {
                out.add(
                    CachedAyahEntity(
                        surahNumber = c.getInt(c.getColumnIndexOrThrow("surahNumber")),
                        numberInSurah = c.getInt(c.getColumnIndexOrThrow("numberInSurah")),
                        globalNumber = c.getInt(c.getColumnIndexOrThrow("globalNumber")),
                        arabicText = c.getString(c.getColumnIndexOrThrow("arabicText")),
                        frenchText = c.getString(c.getColumnIndexOrThrow("frenchText")),
                        englishText = c.getString(c.getColumnIndexOrThrow("englishText")),
                        audioUrl = c.getString(c.getColumnIndexOrThrow("audioUrl"))
                    )
                )
            }
        }
        return out
    }

    @Synchronized
    fun upsertAyahs(list: List<CachedAyahEntity>) {
        if (list.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            list.forEach { a ->
                val cv = ContentValues().apply {
                    put("surahNumber", a.surahNumber)
                    put("numberInSurah", a.numberInSurah)
                    put("globalNumber", a.globalNumber)
                    put("arabicText", a.arabicText)
                    put("frenchText", a.frenchText)
                    put("englishText", a.englishText)
                    put("audioUrl", a.audioUrl)
                }
                db.insertWithOnConflict("cached_ayahs", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun hadithCount(): Int {
        readableDatabase.rawQuery("SELECT COUNT(*) FROM cached_hadiths", null).useCompat { c ->
            return if (c.moveToFirst()) c.getInt(0) else 0
        }
    }

    @Synchronized
    fun getHadiths(collectionId: String): List<CachedHadithEntity> {
        val out = mutableListOf<CachedHadithEntity>()
        readableDatabase.rawQuery(
            "SELECT * FROM cached_hadiths WHERE collectionId = ? ORDER BY hadithNumber ASC LIMIT 120",
            arrayOf(collectionId)
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readHadith(c))
        }
        return out
    }

    @Synchronized
    fun searchHadiths(query: String): List<CachedHadithEntity> {
        val out = mutableListOf<CachedHadithEntity>()
        val like = "%$query%"
        readableDatabase.rawQuery(
            "SELECT * FROM cached_hadiths WHERE translatedText LIKE ? OR arabicText LIKE ? LIMIT 40",
            arrayOf(like, like)
        ).useCompat { c ->
            while (c.moveToNext()) out.add(readHadith(c))
        }
        return out
    }

    @Synchronized
    fun upsertHadiths(list: List<CachedHadithEntity>) {
        if (list.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            list.forEach { h ->
                val cv = ContentValues().apply {
                    put("collectionId", h.collectionId)
                    put("collectionTitle", h.collectionTitle)
                    put("sectionNumber", h.sectionNumber)
                    put("hadithNumber", h.hadithNumber)
                    put("arabicText", h.arabicText)
                    put("translatedText", h.translatedText)
                    put("grade", h.grade)
                    put("updatedAt", h.updatedAt)
                }
                db.insertWithOnConflict("cached_hadiths", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    // --- Library Books & Media ---
    @Synchronized
    fun getAllBooks(): List<LibraryBookEntity> {
        val out = mutableListOf<LibraryBookEntity>()
        readableDatabase.rawQuery("SELECT * FROM library_books ORDER BY isDownloaded DESC, updatedAt DESC LIMIT 60", null).useCompat { c ->
            while (c.moveToNext()) out.add(readBook(c))
        }
        return out
    }

    @Synchronized
    fun getDownloadedBooks(): List<LibraryBookEntity> {
        val out = mutableListOf<LibraryBookEntity>()
        readableDatabase.rawQuery("SELECT * FROM library_books WHERE isDownloaded = 1 ORDER BY updatedAt DESC", null).useCompat { c ->
            while (c.moveToNext()) out.add(readBook(c))
        }
        return out
    }

    @Synchronized
    fun upsertBook(b: LibraryBookEntity) {
        val cv = ContentValues().apply {
            put("id", b.id)
            put("title", b.title)
            put("author", b.author)
            put("sourceLibrary", b.sourceLibrary)
            put("language", b.language)
            put("format", b.format)
            put("remoteUrl", b.remoteUrl)
            put("localFilePath", b.localFilePath)
            put("summary", b.summary)
            put("isDownloaded", if (b.isDownloaded) 1 else 0)
            put("sizeBytes", b.sizeBytes)
            put("updatedAt", b.updatedAt)
        }
        writableDatabase.insertWithOnConflict("library_books", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    @Synchronized
    fun deleteBook(id: String) {
        writableDatabase.delete("library_books", "id = ?", arrayOf(id))
    }

    @Synchronized
    fun getAllAudioItems(): List<AudioItemEntity> {
        val out = mutableListOf<AudioItemEntity>()
        readableDatabase.rawQuery("SELECT * FROM audio_items ORDER BY isDownloaded DESC, updatedAt DESC LIMIT 120", null).useCompat { c ->
            while (c.moveToNext()) out.add(readAudioItem(c))
        }
        return out
    }

    @Synchronized
    fun upsertAudioItems(list: List<AudioItemEntity>) {
        if (list.isEmpty()) return
        val db = writableDatabase
        db.beginTransaction()
        try {
            list.forEach { upsertAudioInternal(db, it) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    @Synchronized
    fun upsertAudioItem(item: AudioItemEntity) {
        upsertAudioInternal(writableDatabase, item)
    }

    private fun upsertAudioInternal(db: SQLiteDatabase, a: AudioItemEntity) {
        val cv = ContentValues().apply {
            put("id", a.id)
            put("title", a.title)
            put("category", a.category)
            put("subtitle", a.subtitle)
            put("sourceName", a.sourceName)
            put("streamUrl", a.streamUrl)
            put("localFilePath", a.localFilePath)
            put("durationLabel", a.durationLabel)
            put("isDownloaded", if (a.isDownloaded) 1 else 0)
            put("sizeBytes", a.sizeBytes)
            put("updatedAt", a.updatedAt)
        }
        db.insertWithOnConflict("audio_items", null, cv, SQLiteDatabase.CONFLICT_REPLACE)
    }

    // --- Row mappers ---
    private fun providerValues(p: ProviderEntity): ContentValues = ContentValues().apply {
        put("name", p.name)
        put("type", p.type)
        put("baseUrl", p.baseUrl)
        put("apiKey", p.apiKey)
        put("modelId", p.modelId)
        put("apiFormat", p.apiFormat)
        put("customHeadersJson", p.customHeadersJson)
        put("timeoutSeconds", p.timeoutSeconds)
        put("maxOutputTokens", p.maxOutputTokens)
        put("contextLimitTokens", p.contextLimitTokens)
        put("enabled", if (p.enabled) 1 else 0)
        put("priority", p.priority)
        put("lastVerifiedAt", p.lastVerifiedAt)
        put("lastVerifiedModel", p.lastVerifiedModel)
        put("lastStatus", p.lastStatus)
    }

    private fun readProvider(c: Cursor): ProviderEntity = ProviderEntity(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        name = c.getString(c.getColumnIndexOrThrow("name")),
        type = c.getString(c.getColumnIndexOrThrow("type")),
        baseUrl = c.getString(c.getColumnIndexOrThrow("baseUrl")),
        apiKey = c.getString(c.getColumnIndexOrThrow("apiKey")),
        modelId = c.getString(c.getColumnIndexOrThrow("modelId")),
        apiFormat = c.getString(c.getColumnIndexOrThrow("apiFormat")),
        customHeadersJson = c.getString(c.getColumnIndexOrThrow("customHeadersJson")),
        timeoutSeconds = c.getInt(c.getColumnIndexOrThrow("timeoutSeconds")),
        maxOutputTokens = c.getInt(c.getColumnIndexOrThrow("maxOutputTokens")),
        contextLimitTokens = c.getInt(c.getColumnIndexOrThrow("contextLimitTokens")),
        enabled = c.getInt(c.getColumnIndexOrThrow("enabled")) == 1,
        priority = c.getInt(c.getColumnIndexOrThrow("priority")),
        lastVerifiedAt = c.getLong(c.getColumnIndexOrThrow("lastVerifiedAt")),
        lastVerifiedModel = c.getString(c.getColumnIndexOrThrow("lastVerifiedModel")),
        lastStatus = c.getString(c.getColumnIndexOrThrow("lastStatus"))
    )

    private fun readModel(c: Cursor): DiscoveredModelEntity = DiscoveredModelEntity(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        providerId = c.getLong(c.getColumnIndexOrThrow("providerId")),
        modelId = c.getString(c.getColumnIndexOrThrow("modelId")),
        displayName = c.getString(c.getColumnIndexOrThrow("displayName")),
        source = c.getString(c.getColumnIndexOrThrow("source")),
        isVerified = c.getInt(c.getColumnIndexOrThrow("isVerified")) == 1,
        lastLatencyMs = c.getLong(c.getColumnIndexOrThrow("lastLatencyMs")),
        lastError = c.getString(c.getColumnIndexOrThrow("lastError")),
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
    )

    private fun conversationValues(conv: ConversationEntity): ContentValues = ContentValues().apply {
        put("title", conv.title)
        put("moduleType", conv.moduleType)
        put("systemPrompt", conv.systemPrompt)
        put("lastEngineUsed", conv.lastEngineUsed)
        put("messageCount", conv.messageCount)
        put("createdAt", conv.createdAt)
        put("updatedAt", conv.updatedAt)
    }

    private fun readConversation(c: Cursor): ConversationEntity = ConversationEntity(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        title = c.getString(c.getColumnIndexOrThrow("title")),
        moduleType = c.getString(c.getColumnIndexOrThrow("moduleType")),
        systemPrompt = c.getString(c.getColumnIndexOrThrow("systemPrompt")),
        lastEngineUsed = c.getString(c.getColumnIndexOrThrow("lastEngineUsed")),
        messageCount = c.getInt(c.getColumnIndexOrThrow("messageCount")),
        createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt")),
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
    )

    private fun readMessage(c: Cursor): MessageEntity = MessageEntity(
        id = c.getLong(c.getColumnIndexOrThrow("id")),
        conversationId = c.getLong(c.getColumnIndexOrThrow("conversationId")),
        role = c.getString(c.getColumnIndexOrThrow("role")),
        content = c.getString(c.getColumnIndexOrThrow("content")),
        engineSource = c.getString(c.getColumnIndexOrThrow("engineSource")),
        providerName = c.getString(c.getColumnIndexOrThrow("providerName")),
        modelUsed = c.getString(c.getColumnIndexOrThrow("modelUsed")),
        latencyMs = c.getLong(c.getColumnIndexOrThrow("latencyMs")),
        isError = c.getInt(c.getColumnIndexOrThrow("isError")) == 1,
        timestamp = c.getLong(c.getColumnIndexOrThrow("timestamp"))
    )

    private fun readHadith(c: Cursor): CachedHadithEntity = CachedHadithEntity(
        collectionId = c.getString(c.getColumnIndexOrThrow("collectionId")),
        collectionTitle = c.getString(c.getColumnIndexOrThrow("collectionTitle")),
        sectionNumber = c.getInt(c.getColumnIndexOrThrow("sectionNumber")),
        hadithNumber = c.getInt(c.getColumnIndexOrThrow("hadithNumber")),
        arabicText = c.getString(c.getColumnIndexOrThrow("arabicText")),
        translatedText = c.getString(c.getColumnIndexOrThrow("translatedText")),
        grade = c.getString(c.getColumnIndexOrThrow("grade")),
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
    )

    private fun readBook(c: Cursor): LibraryBookEntity = LibraryBookEntity(
        id = c.getString(c.getColumnIndexOrThrow("id")),
        title = c.getString(c.getColumnIndexOrThrow("title")),
        author = c.getString(c.getColumnIndexOrThrow("author")),
        sourceLibrary = c.getString(c.getColumnIndexOrThrow("sourceLibrary")),
        language = c.getString(c.getColumnIndexOrThrow("language")),
        format = c.getString(c.getColumnIndexOrThrow("format")),
        remoteUrl = c.getString(c.getColumnIndexOrThrow("remoteUrl")),
        localFilePath = c.getString(c.getColumnIndexOrThrow("localFilePath")),
        summary = c.getString(c.getColumnIndexOrThrow("summary")),
        isDownloaded = c.getInt(c.getColumnIndexOrThrow("isDownloaded")) == 1,
        sizeBytes = c.getLong(c.getColumnIndexOrThrow("sizeBytes")),
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
    )

    private fun readAudioItem(c: Cursor): AudioItemEntity = AudioItemEntity(
        id = c.getString(c.getColumnIndexOrThrow("id")),
        title = c.getString(c.getColumnIndexOrThrow("title")),
        category = c.getString(c.getColumnIndexOrThrow("category")),
        subtitle = c.getString(c.getColumnIndexOrThrow("subtitle")),
        sourceName = c.getString(c.getColumnIndexOrThrow("sourceName")),
        streamUrl = c.getString(c.getColumnIndexOrThrow("streamUrl")),
        localFilePath = c.getString(c.getColumnIndexOrThrow("localFilePath")),
        durationLabel = c.getString(c.getColumnIndexOrThrow("durationLabel")),
        isDownloaded = c.getInt(c.getColumnIndexOrThrow("isDownloaded")) == 1,
        sizeBytes = c.getLong(c.getColumnIndexOrThrow("sizeBytes")),
        updatedAt = c.getLong(c.getColumnIndexOrThrow("updatedAt"))
    )

    companion object {
        private const val DB_VERSION = 1

        @Volatile
        private var instance: IceDbHelper? = null

        fun getInstance(context: Context): IceDbHelper {
            return instance ?: synchronized(this) {
                instance ?: IceDbHelper(context, "ice_ai_hybrid.db").also { instance = it }
            }
        }

        fun createInMemoryForTest(context: Context): IceDbHelper {
            return IceDbHelper(context, null)
        }
    }
}
