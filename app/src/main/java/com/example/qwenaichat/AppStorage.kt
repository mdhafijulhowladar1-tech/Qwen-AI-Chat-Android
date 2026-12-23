package com.example.qwenaichat

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow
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

    @Insert
    suspend fun insert(message: StoredMessage)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun clearConversation(conversationId: String)
}

@Database(entities = [StoredMessage::class], version = 1, exportSchema = false)
abstract class QwenDatabase : RoomDatabase() {
    abstract fun messages(): ChatMessageDao

    companion object {
        @Volatile private var INSTANCE: QwenDatabase? = null

        fun get(context: Context): QwenDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QwenDatabase::class.java,
                    "qwen_chat.db"
                ).build().also { INSTANCE = it }
            }
    }
}

data class UserSettings(
    val modelChoice: String = "Both models",
    val embeddingChoice: String = "Both embedding options",
    val languageChoice: String = "Both languages"
)

class AppRepository(context: Context) {
    private val dao = QwenDatabase.get(context).messages()
    private val dataStore = context.applicationContext.settingsStore

    val messages: Flow<List<StoredMessage>> = dao.observeConversation("default")

    val settings: Flow<UserSettings> = dataStore.data.map { prefs ->
        UserSettings(
            modelChoice = prefs[MODEL_KEY] ?: "Both models",
            embeddingChoice = prefs[EMBEDDING_KEY] ?: "Both embedding options",
            languageChoice = prefs[LANGUAGE_KEY] ?: "Both languages"
        )
    }

    suspend fun addMessage(role: String, content: String) {
        dao.insert(StoredMessage(role = role, content = content))
    }

    suspend fun clearChat() = dao.clearConversation("default")

    suspend fun saveModelChoice(value: String) {
        dataStore.edit { it[MODEL_KEY] = value }
    }

    suspend fun saveEmbeddingChoice(value: String) {
        dataStore.edit { it[EMBEDDING_KEY] = value }
    }

    suspend fun saveLanguageChoice(value: String) {
        dataStore.edit { it[LANGUAGE_KEY] = value }
    }

    private companion object {
        val MODEL_KEY = stringPreferencesKey("model_choice")
        val EMBEDDING_KEY = stringPreferencesKey("embedding_choice")
        val LANGUAGE_KEY = stringPreferencesKey("language_choice")
    }
}
