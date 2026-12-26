package com.example.data.repository

import com.example.data.local.NoteCircleDao
import com.example.data.local.SeedData
import com.example.data.model.CommentEntity
import com.example.data.model.ConversationPreview
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.UserProfileEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.util.UUID

class NoteCircleRepository(private val dao: NoteCircleDao) {

    val currentUser: Flow<UserProfileEntity?> = dao.observeCurrentUser()
    val allUsers: Flow<List<UserProfileEntity>> = dao.observeAllUsers()
    val allNotes: Flow<List<NoteEntity>> = dao.observeAllNotes()
    val allFriendships: Flow<List<FriendshipEntity>> = dao.observeAllFriendships()
    val allMessages: Flow<List<MessageEntity>> = dao.observeAllMessages()

    val conversations: Flow<List<ConversationPreview>> = combine(
        dao.observeCurrentUser(),
        dao.observeAllUsers(),
        dao.observeAllMessages()
    ) { me, users, messages ->
        if (me == null) return@combine emptyList()
        val userMap = users.associateBy { it.uid }
        messages
            .groupBy { it.conversationId }
            .mapNotNull { (_, thread) ->
                val last = thread.maxByOrNull { it.sentAt } ?: return@mapNotNull null
                val otherId = if (last.senderId == me.uid) last.recipientId else last.senderId
                val otherUser = userMap[otherId] ?: return@mapNotNull null
                val unread = thread.count { it.recipientId == me.uid && !it.isRead }
                ConversationPreview(
                    otherUser = otherUser,
                    lastMessage = last,
                    unreadCount = unread
                )
            }
            .sortedByDescending { it.lastMessage.sentAt }
    }

    suspend fun ensureCommunitySeeded() {
        if (dao.countUsers() == 0) {
            dao.insertUsersIgnore(SeedData.communityUsers)
            dao.insertNotesIgnore(SeedData.starterNotes)
            dao.insertCommentsIgnore(SeedData.starterComments)
            dao.insertFriendshipsIgnore(SeedData.starterFriendships)
        }
    }

    suspend fun createOrUpdateCurrentUser(
        displayName: String,
        rawHandle: String,
        bio: String,
        avatarColorHex: String
    ): Result<UserProfileEntity> {
        val cleanName = displayName.trim()
        val cleanHandle = rawHandle.trim().lowercase().removePrefix("@")
            .replace(Regex("[^a-z0-9_]"), "")
        if (cleanName.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please enter your display name"))
        }
        if (cleanHandle.length !in 3..20) {
            return Result.failure(
                IllegalArgumentException("Handle needs 3–20 letters, numbers, or underscores")
            )
        }

        val existingCurrent = dao.getCurrentUserOnce()
        val handleOwner = dao.findUserByHandle(cleanHandle)
        if (handleOwner != null && handleOwner.uid != existingCurrent?.uid) {
            return Result.failure(IllegalArgumentException("@$cleanHandle is already taken"))
        }

        val isNewAccount = existingCurrent == null
        val uid = existingCurrent?.uid ?: "me_${UUID.randomUUID().toString().take(8)}"
        val profile = UserProfileEntity(
            uid = uid,
            handle = cleanHandle,
            displayName = cleanName,
            bio = bio.trim().ifEmpty { "Sharing notes and ideas on NoteCircle." },
            avatarColorHex = avatarColorHex,
            isCurrentUser = true,
            joinedAt = existingCurrent?.joinedAt ?: System.currentTimeMillis()
        )
        dao.upsertUser(profile)

        if (isNewAccount) {
            dao.insertUsersIgnore(SeedData.communityUsers)
            dao.insertNotesIgnore(SeedData.starterNotes)
            dao.insertCommentsIgnore(SeedData.starterComments)
            dao.insertFriendshipsIgnore(SeedData.starterFriendships)
            dao.insertMessagesIgnore(SeedData.starterMessagesFor(uid))
        } else {
            dao.updateAuthorInfoInNotes(uid, profile.displayName, profile.handle, profile.avatarColorHex)
            dao.updateAuthorInfoInComments(uid, profile.displayName, profile.handle, profile.avatarColorHex)
        }

        return Result.success(profile)
    }

    fun observeNote(noteId: String): Flow<NoteEntity?> = dao.observeNoteById(noteId)

    fun observeComments(noteId: String): Flow<List<CommentEntity>> =
        dao.observeCommentsForNote(noteId)

    fun observeUser(uid: String): Flow<UserProfileEntity?> = dao.observeUserById(uid)

    fun observeConversation(currentUserId: String, otherUserId: String): Flow<List<MessageEntity>> {
        return dao.observeConversation(SeedData.conversationIdFor(currentUserId, otherUserId))
    }

    suspend fun saveNote(
        editingNoteId: String?,
        title: String,
        content: String,
        category: String,
        paperStyle: String,
        visibility: String,
        imageUri: String?
    ): Result<NoteEntity> {
        val me = dao.getCurrentUserOnce()
            ?: return Result.failure(IllegalStateException("Create your profile ID first"))
        val cleanContent = content.trim()
        if (cleanContent.isEmpty()) {
            return Result.failure(IllegalArgumentException("Please write something before sharing"))
        }

        val existing = editingNoteId?.let { dao.getNoteOnce(it) }
        val note = if (existing != null) {
            existing.copy(
                title = title.trim(),
                content = cleanContent,
                category = category,
                paperStyle = paperStyle,
                visibility = visibility,
                imageUri = imageUri
            )
        } else {
            NoteEntity(
                id = "note_${UUID.randomUUID().toString().take(10)}",
                authorId = me.uid,
                authorName = me.displayName,
                authorHandle = me.handle,
                authorAvatarColor = me.avatarColorHex,
                title = title.trim(),
                content = cleanContent,
                category = category,
                paperStyle = paperStyle,
                visibility = visibility,
                imageUri = imageUri,
                createdAt = System.currentTimeMillis()
            )
        }
        dao.upsertNote(note)
        return Result.success(note)
    }

    suspend fun deleteNote(noteId: String) {
        dao.deleteCommentsForNote(noteId)
        dao.deleteNoteById(noteId)
    }

    suspend fun toggleLike(note: NoteEntity) {
        val nextLiked = !note.isLikedByMe
        val nextCount = (note.likesCount + if (nextLiked) 1 else -1).coerceAtLeast(0)
        dao.updateLikeState(note.id, nextLiked, nextCount)
    }

    suspend fun toggleBookmark(note: NoteEntity) {
        dao.updateBookmarkState(note.id, !note.isBookmarked)
    }

    suspend fun addComment(noteId: String, body: String): Result<Unit> {
        val me = dao.getCurrentUserOnce()
            ?: return Result.failure(IllegalStateException("Profile not ready"))
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return Result.failure(IllegalArgumentException("Empty comment"))
        dao.insertComment(
            CommentEntity(
                id = "cmt_${UUID.randomUUID().toString().take(10)}",
                noteId = noteId,
                authorId = me.uid,
                authorName = me.displayName,
                authorHandle = me.handle,
                authorAvatarColor = me.avatarColorHex,
                body = cleanBody,
                createdAt = System.currentTimeMillis()
            )
        )
        dao.incrementCommentCount(noteId)
        return Result.success(Unit)
    }

    suspend fun sendFriendRequest(otherUserId: String) {
        dao.upsertFriendship(
            FriendshipEntity(
                id = "fr_$otherUserId",
                otherUserId = otherUserId,
                status = FriendshipStatus.REQUEST_SENT.name,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun acceptFriendRequest(otherUserId: String) {
        dao.upsertFriendship(
            FriendshipEntity(
                id = "fr_$otherUserId",
                otherUserId = otherUserId,
                status = FriendshipStatus.FRIEND.name,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeFriendship(otherUserId: String) {
        dao.deleteFriendshipByUser(otherUserId)
    }

    suspend fun sendMessage(recipientId: String, body: String): Result<Unit> {
        val me = dao.getCurrentUserOnce()
            ?: return Result.failure(IllegalStateException("Profile not ready"))
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) return Result.failure(IllegalArgumentException("Empty message"))
        val convId = SeedData.conversationIdFor(me.uid, recipientId)
        dao.insertMessage(
            MessageEntity(
                id = "msg_${UUID.randomUUID().toString().take(10)}",
                conversationId = convId,
                senderId = me.uid,
                recipientId = recipientId,
                body = cleanBody,
                sentAt = System.currentTimeMillis(),
                isRead = true
            )
        )
        return Result.success(Unit)
    }

    suspend fun markConversationRead(otherUserId: String) {
        val me = dao.getCurrentUserOnce() ?: return
        val convId = SeedData.conversationIdFor(me.uid, otherUserId)
        dao.markConversationRead(convId, me.uid)
    }
}
