package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AmkhDao {
    @Query("SELECT * FROM agents ORDER BY pinned DESC, parentAgentId IS NOT NULL ASC, createdAt ASC")
    fun observeAgents(): Flow<List<AgentEntity>>

    @Query("SELECT * FROM agents")
    suspend fun getAllAgentsOnce(): List<AgentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgent(agent: AgentEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAgents(agents: List<AgentEntity>)

    @Query("DELETE FROM agents WHERE id = :id OR parentAgentId = :id")
    suspend fun deleteAgentWithChildren(id: String)

    @Query("SELECT * FROM chat_messages WHERE agentId = :agentId ORDER BY timestamp ASC")
    fun observeMessagesForAgent(agentId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp DESC LIMIT 200")
    fun observeRecentMessages(): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(message: ChatMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(messages: List<ChatMessageEntity>)

    @Query("UPDATE chat_messages SET translatedContent = :translated, translatedLang = :lang WHERE id = :messageId")
    suspend fun updateMessageTranslation(messageId: String, translated: String, lang: String)

    @Query("DELETE FROM chat_messages WHERE agentId = :agentId")
    suspend fun clearChatForAgent(agentId: String)

    @Query("SELECT * FROM email_drafts ORDER BY updatedAt DESC")
    fun observeEmailDrafts(): Flow<List<EmailDraftEntity>>

    @Query("SELECT * FROM email_drafts ORDER BY updatedAt DESC")
    suspend fun getAllEmailDraftsOnce(): List<EmailDraftEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmailDraft(draft: EmailDraftEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEmailDrafts(drafts: List<EmailDraftEntity>)

    @Query("DELETE FROM email_drafts WHERE id = :id")
    suspend fun deleteEmailDraft(id: String)

    @Query("SELECT * FROM task_logs ORDER BY timestamp DESC")
    fun observeTaskLogs(): Flow<List<TaskLogEntity>>

    @Query("SELECT * FROM task_logs ORDER BY timestamp DESC")
    suspend fun getAllTaskLogsOnce(): List<TaskLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLog(log: TaskLogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTaskLogs(logs: List<TaskLogEntity>)

    @Query("SELECT * FROM bridge_messages ORDER BY timestamp DESC LIMIT 250")
    fun observeBridgeMessages(): Flow<List<BridgeMessageEntity>>

    @Query("SELECT * FROM bridge_messages ORDER BY timestamp ASC")
    suspend fun getAllBridgeMessagesOnce(): List<BridgeMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBridgeMessage(message: BridgeMessageEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBridgeMessages(messages: List<BridgeMessageEntity>)

    @Query("DELETE FROM bridge_messages")
    suspend fun clearBridgeMessages()

    @Query("DELETE FROM agents")
    suspend fun clearAgents()

    @Query("DELETE FROM chat_messages")
    suspend fun clearMessages()

    @Query("DELETE FROM email_drafts")
    suspend fun clearEmailDrafts()

    @Query("DELETE FROM task_logs")
    suspend fun clearTaskLogs()
}
