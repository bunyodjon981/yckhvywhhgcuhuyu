package com.example.data

import kotlinx.coroutines.flow.Flow

class KlaudRepository(private val database: KlaudDatabase) {
    private val projectDao = database.projectDao()
    private val conversationDao = database.conversationDao()
    private val messageDao = database.messageDao()

    val projects: Flow<List<ProjectEntity>> = projectDao.observeProjects()
    val conversations: Flow<List<ConversationEntity>> = conversationDao.observeConversations()
    val codeMessages: Flow<List<MessageEntity>> = messageDao.observeMessagesWithCode()

    fun observeMessages(conversationId: String): Flow<List<MessageEntity>> =
        messageDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: String): List<MessageEntity> =
        messageDao.getMessagesOnce(conversationId)

    suspend fun getConversation(id: String): ConversationEntity? =
        conversationDao.getConversationById(id)

    suspend fun upsertConversation(conversation: ConversationEntity) =
        conversationDao.upsertConversation(conversation)

    suspend fun renameConversation(id: String, title: String) =
        conversationDao.updateTitle(id, title.trim())

    suspend fun setConversationPinned(id: String, pinned: Boolean) =
        conversationDao.updatePinned(id, pinned)

    suspend fun setConversationModel(id: String, modelId: String) =
        conversationDao.updateModel(id, modelId)

    suspend fun touchConversation(id: String) =
        conversationDao.touchConversation(id)

    suspend fun deleteConversation(id: String) =
        conversationDao.deleteConversation(id)

    suspend fun clearAllConversations() =
        conversationDao.deleteAllConversations()

    suspend fun upsertMessage(message: MessageEntity) =
        messageDao.upsertMessage(message)

    suspend fun updateFeedback(messageId: String, feedback: Int) =
        messageDao.updateFeedback(messageId, feedback)

    suspend fun deleteMessagesFrom(conversationId: String, fromTimestamp: Long) =
        messageDao.deleteMessagesFrom(conversationId, fromTimestamp)

    suspend fun deleteMessage(messageId: String) =
        messageDao.deleteMessage(messageId)

    suspend fun getProject(projectId: String): ProjectEntity? =
        projectDao.getProjectById(projectId)

    suspend fun upsertProject(project: ProjectEntity) =
        projectDao.upsertProject(project)

    suspend fun deleteProject(projectId: String) =
        projectDao.deleteProject(projectId)
}
