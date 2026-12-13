package com.example.data.repository

import com.example.data.local.ChatDao
import com.example.data.local.ChatMessageEntity
import com.example.data.local.ChatSessionEntity
import kotlinx.coroutines.flow.Flow

class ChatRepository(private val chatDao: ChatDao) {

    fun observeSessions(): Flow<List<ChatSessionEntity>> = chatDao.observeAllSessions()

    fun observeMessages(sessionId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessagesForSession(sessionId)

    suspend fun getSession(sessionId: Long): ChatSessionEntity? =
        chatDao.getSessionById(sessionId)

    suspend fun getMessagesOnce(sessionId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesForSessionOnce(sessionId)

    suspend fun createSession(
        title: String,
        modelPresetId: String,
        personaId: String
    ): Long {
        val now = System.currentTimeMillis()
        return chatDao.insertSession(
            ChatSessionEntity(
                title = title,
                modelPresetId = modelPresetId,
                personaId = personaId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateSessionTitle(sessionId: Long, title: String) {
        chatDao.updateSessionTitleAndTime(sessionId, title, System.currentTimeMillis())
    }

    suspend fun updateSessionConfig(sessionId: Long, presetId: String, personaId: String) {
        chatDao.updateSessionConfig(sessionId, presetId, personaId, System.currentTimeMillis())
    }

    suspend fun addMessage(
        sessionId: Long,
        isUser: Boolean,
        text: String,
        imageUri: String? = null,
        hasAudio: Boolean = false,
        modelBadge: String? = null
    ): Long {
        val id = chatDao.insertMessage(
            ChatMessageEntity(
                sessionId = sessionId,
                isUser = isUser,
                text = text,
                imageUri = imageUri,
                hasAudio = hasAudio,
                modelBadge = modelBadge
            )
        )
        val session = chatDao.getSessionById(sessionId)
        if (session != null) {
            chatDao.updateSessionTitleAndTime(sessionId, session.title, System.currentTimeMillis())
        }
        return id
    }

    suspend fun deleteSession(sessionId: Long) = chatDao.deleteSession(sessionId)

    suspend fun clearAllSessions() = chatDao.clearAllSessions()
}
