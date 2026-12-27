package com.example.data.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class FriendshipStatus {
    FRIEND,
    REQUEST_SENT,
    REQUEST_RECEIVED
}

enum class NoteVisibility(val label: String) {
    PUBLIC("Public"),
    FRIENDS_ONLY("Friends")
}

object NoteCategories {
    val ALL = listOf("Thought", "Story", "Poem", "Idea", "Diary", "Quote")
}

@Entity(
    tableName = "users",
    indices = [Index(value = ["handle"], unique = true)]
)
data class UserProfileEntity(
    @PrimaryKey val uid: String,
    val handle: String,
    val displayName: String,
    val bio: String,
    val avatarColorHex: String,
    val isCurrentUser: Boolean = false,
    val joinedAt: Long = System.currentTimeMillis(),
    val nickname: String = "",
    val avatarUrl: String = "",
    val avatarStoragePath: String = "",
    val city: String = ""
)

object CitySuggestions {
    const val DEFAULT_CITY = "Munshiganj"
    val MUNSHIGANJ_AREAS = listOf(
        "Munshiganj",
        "Munshiganj Sadar",
        "Tongibari",
        "Sirajdikhan",
        "Louhajang",
        "Sreenagar",
        "Gazaria"
    )

    fun isMunshiganj(city: String): Boolean {
        val norm = city.trim().lowercase()
        if (norm.isEmpty()) return false
        return norm.contains("munshiganj") ||
            norm.contains("munshigonj") ||
            norm.contains("munshignaj") ||
            MUNSHIGANJ_AREAS.drop(1).any { norm.contains(it.lowercase()) }
    }
}

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarColor: String,
    val title: String,
    val content: String,
    val category: String,
    val paperStyle: String,
    val visibility: String, // PUBLIC or FRIENDS_ONLY
    val imageUri: String? = null,
    val likesCount: Int = 0,
    val isLikedByMe: Boolean = false,
    val commentsCount: Int = 0,
    val isBookmarked: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val songTitle: String = "",
    val songArtist: String = "",
    val songUrl: String = "",
    val songStoragePath: String = "",
    val isReel: Boolean = false,
    val viewCount: Int = 0
)

@Entity(
    tableName = "comments",
    indices = [Index(value = ["noteId"])]
)
data class CommentEntity(
    @PrimaryKey val id: String,
    val noteId: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarColor: String,
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "friendships",
    indices = [Index(value = ["otherUserId"], unique = true)]
)
data class FriendshipEntity(
    @PrimaryKey val id: String,
    val otherUserId: String,
    val status: String, // FriendshipStatus.name
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "messages",
    indices = [Index(value = ["conversationId"])]
)
data class MessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val senderId: String,
    val recipientId: String,
    val body: String,
    val sentAt: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

data class ConversationPreview(
    val otherUser: UserProfileEntity,
    val lastMessage: MessageEntity,
    val unreadCount: Int
)
