package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CommentEntity
import com.example.data.model.FriendshipEntity
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.UserProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface NoteCircleDao {

    // Users
    @Query("SELECT * FROM users WHERE isCurrentUser = 1 LIMIT 1")
    fun observeCurrentUser(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM users WHERE isCurrentUser = 1 LIMIT 1")
    suspend fun getCurrentUserOnce(): UserProfileEntity?

    @Query("SELECT * FROM users ORDER BY displayName ASC")
    fun observeAllUsers(): Flow<List<UserProfileEntity>>

    @Query("SELECT * FROM users WHERE uid = :uid LIMIT 1")
    fun observeUserById(uid: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM users WHERE handle = :handle LIMIT 1")
    suspend fun findUserByHandle(handle: String): UserProfileEntity?

    @Query("SELECT COUNT(*) FROM users")
    suspend fun countUsers(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertUser(user: UserProfileEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertUsersIgnore(users: List<UserProfileEntity>)

    // Notes
    @Query("SELECT * FROM notes ORDER BY createdAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    fun observeNoteById(noteId: String): Flow<NoteEntity?>

    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteOnce(noteId: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertNotesIgnore(notes: List<NoteEntity>)

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: String)

    @Query(
        "UPDATE notes SET authorName = :name, authorHandle = :handle, authorAvatarColor = :color WHERE authorId = :uid"
    )
    suspend fun updateAuthorInfoInNotes(uid: String, name: String, handle: String, color: String)

    @Query("UPDATE notes SET isLikedByMe = :liked, likesCount = :newCount WHERE id = :noteId")
    suspend fun updateLikeState(noteId: String, liked: Boolean, newCount: Int)

    @Query("UPDATE notes SET isBookmarked = :bookmarked WHERE id = :noteId")
    suspend fun updateBookmarkState(noteId: String, bookmarked: Boolean)

    @Query("UPDATE notes SET commentsCount = commentsCount + 1 WHERE id = :noteId")
    suspend fun incrementCommentCount(noteId: String)

    // Comments
    @Query("SELECT * FROM comments WHERE noteId = :noteId ORDER BY createdAt ASC")
    fun observeCommentsForNote(noteId: String): Flow<List<CommentEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertComment(comment: CommentEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCommentsIgnore(comments: List<CommentEntity>)

    @Query("DELETE FROM comments WHERE noteId = :noteId")
    suspend fun deleteCommentsForNote(noteId: String)

    @Query(
        "UPDATE comments SET authorName = :name, authorHandle = :handle, authorAvatarColor = :color WHERE authorId = :uid"
    )
    suspend fun updateAuthorInfoInComments(uid: String, name: String, handle: String, color: String)

    // Friendships
    @Query("SELECT * FROM friendships ORDER BY updatedAt DESC")
    fun observeAllFriendships(): Flow<List<FriendshipEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFriendship(friendship: FriendshipEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertFriendshipsIgnore(friendships: List<FriendshipEntity>)

    @Query("DELETE FROM friendships WHERE otherUserId = :otherUserId")
    suspend fun deleteFriendshipByUser(otherUserId: String)

    // Messages
    @Query("SELECT * FROM messages ORDER BY sentAt ASC")
    fun observeAllMessages(): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE conversationId = :conversationId ORDER BY sentAt ASC")
    fun observeConversation(conversationId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMessagesIgnore(messages: List<MessageEntity>)

    @Query("UPDATE messages SET isRead = 1 WHERE conversationId = :conversationId AND recipientId = :currentUserId AND isRead = 0")
    suspend fun markConversationRead(conversationId: String, currentUserId: String)
}
