package com.example.qwenaichat

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsStore by preferencesDataStore(name = "qwen_settings")

@Entity(tableName = "chat_messages")
data class StoredMessage(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: String = "default",
    val role: String,
    val content: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC, id ASC")
    fun observeConversation(conversationId: String): Flow<List<StoredMessage>>
    @Insert suspend fun insert(message: StoredMessage)
    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun clearConversation(conversationId: String)
}

@Entity(tableName = "local_embeddings", primaryKeys = ["documentId", "chunkIndex", "mode"])
data class StoredEmbedding(
    val documentId: String,
    val chunkIndex: Int,
    val mode: String,
    val text: String,
    val dimensions: Int,
    val encodedVector: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Dao
interface EmbeddingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<StoredEmbedding>)
    @Query("SELECT * FROM local_embeddings WHERE documentId = :documentId ORDER BY chunkIndex ASC")
    suspend fun forDocument(documentId: String): List<StoredEmbedding>
    @Query("SELECT * FROM local_embeddings WHERE mode = :mode ORDER BY createdAt DESC")
    fun observeMode(mode: String): Flow<List<StoredEmbedding>>
    @Query("SELECT * FROM local_embeddings WHERE mode = :mode")
    suspend fun allForMode(mode: String): List<StoredEmbedding>
    @Query("DELETE FROM local_embeddings WHERE documentId = :documentId AND mode = :mode")
    suspend fun deleteDocumentMode(documentId: String, mode: String)
    @Query("DELETE FROM local_embeddings WHERE documentId = :documentId")
    suspend fun deleteDocument(documentId: String)
}

@Entity(tableName = "imported_documents")
data class ImportedDocument(
    @PrimaryKey val id: String,
    val title: String,
    val mimeType: String,
    val sourceUri: String,
    val extractedText: String,
    val characterCount: Int,
    val importedAt: Long = System.currentTimeMillis()
)

@Dao
interface ImportedDocumentDao {
    @Query("SELECT * FROM imported_documents ORDER BY importedAt DESC")
    fun observeAll(): Flow<List<ImportedDocument>>
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(document: ImportedDocument)
    @Query("DELETE FROM imported_documents WHERE id = :id")
    suspend fun delete(id: String)
}

@Database(
    entities = [StoredMessage::class, StoredEmbedding::class, ImportedDocument::class],
    version = 3,
    exportSchema = false
)
abstract class QwenDatabase : RoomDatabase() {
    abstract fun messages(): ChatMessageDao
    abstract fun embeddings(): EmbeddingDao
    abstract fun documents(): ImportedDocumentDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS local_embeddings (" +
                        "documentId TEXT NOT NULL, chunkIndex INTEGER NOT NULL, mode TEXT NOT NULL, " +
                        "text TEXT NOT NULL, dimensions INTEGER NOT NULL, encodedVector TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, PRIMARY KEY(documentId, chunkIndex, mode))"
                )
            }
        }
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS imported_documents (" +
                        "id TEXT NOT NULL PRIMARY KEY, title TEXT NOT NULL, mimeType TEXT NOT NULL, " +
                        "sourceUri TEXT NOT NULL, extractedText TEXT NOT NULL, characterCount INTEGER NOT NULL, " +
                        "importedAt INTEGER NOT NULL)"
                )
            }
        }

        @Volatile private var INSTANCE: QwenDatabase? = null
        fun get(context: Context): QwenDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext, QwenDatabase::class.java, "qwen_chat.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
            }
    }
}

data class UserSettings(
    val modelChoice: String = "Both models",
    val embeddingChoice: String = "Both local methods",
    val languageChoice: String = "Both languages"
)

class AppRepository(context: Context) {
    private val database = QwenDatabase.get(context)
    private val dao = database.messages()
    private val embeddingDao = database.embeddings()
    private val documentDao = database.documents()
    private val dataStore = context.applicationContext.settingsStore

    val messages: Flow<List<StoredMessage>> = dao.observeConversation("default")
    val documents: Flow<List<ImportedDocument>> = documentDao.observeAll()
    val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            modelChoice = prefs[MODEL_KEY] ?: "Both models",
            embeddingChoice = prefs[EMBEDDING_KEY] ?: "Both local methods",
            languageChoice = prefs[LANGUAGE_KEY] ?: "Both languages"
        )
    }

    suspend fun addMessage(role: String, content: String) {
        dao.insert(StoredMessage(role = role, content = content))
    }
    suspend fun clearChat() = dao.clearConversation("default")
    suspend fun saveDocument(document: ImportedDocument) = documentDao.insert(document)
    suspend fun deleteDocument(id: String) {
        documentDao.delete(id)
        embeddingDao.deleteDocument(id)
    }

    suspend fun saveEmbeddings(documentId: String, chunks: List<String>, mode: EmbeddingMode) {
        require(documentId.isNotBlank()) { "Document ID cannot be blank." }
        val records = chunks.mapIndexedNotNull { index, chunk ->
            if (chunk.isBlank()) null else {
                val vector = LocalEmbeddingEngine.embed(chunk, mode)
                StoredEmbedding(documentId, index, mode.settingValue, chunk, vector.dimensions, vector.encodedVector)
            }
        }
        embeddingDao.deleteDocumentMode(documentId, mode.settingValue)
        if (records.isNotEmpty()) embeddingDao.upsertAll(records)
    }
    suspend fun embeddingsForDocument(documentId: String): List<StoredEmbedding> = embeddingDao.forDocument(documentId)
    suspend fun saveBothEmbeddings(documentId: String, chunks: List<String>) {
        saveEmbeddings(documentId, chunks, EmbeddingMode.DENSE)
        saveEmbeddings(documentId, chunks, EmbeddingMode.SPARSE)
    }
    fun observeEmbeddings(mode: EmbeddingMode): Flow<List<StoredEmbedding>> = embeddingDao.observeMode(mode.settingValue)
    suspend fun searchSimilar(text: String, mode: EmbeddingMode, limit: Int = 5): List<Pair<StoredEmbedding, Float>> {
        require(limit in 1..50) { "Result limit must be between 1 and 50." }
        val queryVector = LocalEmbeddingEngine.embed(text, mode)
        return embeddingDao.allForMode(mode.settingValue).mapNotNull { record ->
            runCatching {
                val stored = LocalEmbedding(mode, record.dimensions, record.encodedVector)
                record to LocalEmbeddingEngine.cosineSimilarity(queryVector, stored)
            }.getOrNull()
        }.sortedByDescending { it.second }.take(limit)
    }
    suspend fun indexDocument(document: ImportedDocument) {
        saveBothEmbeddings(document.id, RagKnowledgeBase.chunks(document.extractedText))
    }

    suspend fun retrieveKnowledgeContext(query: String, embeddingChoice: String): String {
        if (embeddingChoice == "Disabled" || query.isBlank()) return ""
        val modes = when (embeddingChoice) {
            EmbeddingMode.DENSE.settingValue -> listOf(EmbeddingMode.DENSE)
            EmbeddingMode.SPARSE.settingValue -> listOf(EmbeddingMode.SPARSE)
            else -> listOf(EmbeddingMode.DENSE, EmbeddingMode.SPARSE)
        }
        val savedDocuments = documents.first()
        for (document in savedDocuments) {
            val existing = embeddingDao.forDocument(document.id)
            for (mode in modes) {
                if (existing.none { it.mode == mode.settingValue }) {
                    saveEmbeddings(document.id, RagKnowledgeBase.chunks(document.extractedText), mode)
                }
            }
        }
        val matches = modes.flatMap { mode -> searchSimilar(query, mode, 8) }
        return RagKnowledgeBase.context(matches)
    }

    suspend fun deleteDocumentEmbeddings(documentId: String) = embeddingDao.deleteDocument(documentId)

    suspend fun saveModelChoice(value: String) { dataStore.edit { it[MODEL_KEY] = value } }
    suspend fun saveEmbeddingChoice(value: String) { dataStore.edit { it[EMBEDDING_KEY] = value } }
    suspend fun saveLanguageChoice(value: String) { dataStore.edit { it[LANGUAGE_KEY] = value } }

    private companion object {
        val MODEL_KEY = stringPreferencesKey("model_choice")
        val EMBEDDING_KEY = stringPreferencesKey("embedding_choice")
        val LANGUAGE_KEY = stringPreferencesKey("language_choice")
    }
}
