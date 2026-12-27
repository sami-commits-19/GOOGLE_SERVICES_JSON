package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    @DocumentId val docId: String = "",
    val uid: String = "",
    val handle: String = "",
    val displayName: String = "",
    val nickname: String = "",
    val avatarUrl: String = "",
    val avatarStoragePath: String = "",
    val city: String = "",
    val bio: String = "",
    val avatarColorHex: String = "#1E3A5F",
    val profileVisibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(currentUid: String): UserProfileEntity = UserProfileEntity(
        uid = uid.ifBlank { docId },
        handle = handle,
        displayName = displayName,
        nickname = nickname,
        avatarUrl = avatarUrl,
        avatarStoragePath = avatarStoragePath,
        city = city,
        bio = bio,
        avatarColorHex = avatarColorHex,
        isCurrentUser = (uid.ifBlank { docId }) == currentUid,
        joinedAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudMediaItem(
    val url: String = "",
    val type: String = "IMAGE",
    val storagePath: String = "",
    val mimeType: String = "image/jpeg"
) {
    fun toUiModel(): MediaItemUi = MediaItemUi(
        url = url,
        type = if (type.equals("VIDEO", ignoreCase = true)) MediaType.VIDEO else MediaType.IMAGE,
        storagePath = storagePath,
        mimeType = mimeType.ifBlank { if (type.equals("VIDEO", ignoreCase = true)) "video/mp4" else "image/jpeg" }
    )

    fun toFirestoreMap(): Map<String, String> = mapOf(
        "url" to url,
        "type" to if (type.equals("VIDEO", ignoreCase = true)) "VIDEO" else "IMAGE",
        "storagePath" to storagePath,
        "mimeType" to mimeType.ifBlank { if (type.equals("VIDEO", ignoreCase = true)) "video/mp4" else "image/jpeg" }
    )
}

@Keep
@IgnoreExtraProperties
data class CloudNote(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarColor: String = "#1E3A5F",
    val title: String = "",
    val content: String = "",
    val category: String = "Thought",
    val paperStyle: String = "cream",
    val visibility: String = "PUBLIC",
    val allowedUids: List<String> = emptyList(),
    val mediaItems: List<CloudMediaItem> = emptyList(),
    val songTitle: String = "",
    val songArtist: String = "",
    val songUrl: String = "",
    val songStoragePath: String = "",
    val isReel: Boolean = false,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val commentCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(liked: Boolean, bookmarked: Boolean): NoteEntity = NoteEntity(
        id = id,
        authorId = authorId,
        authorName = authorName,
        authorHandle = authorHandle,
        authorAvatarColor = authorAvatarColor,
        title = title,
        content = content,
        category = category,
        paperStyle = paperStyle,
        visibility = visibility,
        imageUri = mediaItems.firstOrNull { it.type.equals("IMAGE", ignoreCase = true) }?.url,
        likesCount = likeCount.toInt(),
        isLikedByMe = liked,
        commentsCount = commentCount.toInt(),
        isBookmarked = bookmarked,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis(),
        songTitle = songTitle,
        songArtist = songArtist,
        songUrl = songUrl,
        songStoragePath = songStoragePath,
        isReel = isReel,
        viewCount = viewCount.toInt()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudComment(
    @DocumentId val id: String = "",
    val noteId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarColor: String = "#1E3A5F",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiModel(): CommentEntity = CommentEntity(
        id = id,
        noteId = noteId,
        authorId = authorId,
        authorName = authorName,
        authorHandle = authorHandle,
        authorAvatarColor = authorAvatarColor,
        body = body,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

@Keep
@IgnoreExtraProperties
data class CloudBookmark(
    @DocumentId val id: String = "",
    val noteId: String = "",
    @ServerTimestamp val savedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudFriendship(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val requesterId: String = "",
    val status: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(currentUid: String): FriendshipEntity? {
        val otherUid = memberUids.firstOrNull { it != currentUid } ?: return null
        val uiStatus = when {
            status == "ACCEPTED" -> FriendshipStatus.FRIEND.name
            requesterId == currentUid -> FriendshipStatus.REQUEST_SENT.name
            else -> FriendshipStatus.REQUEST_RECEIVED.name
        }
        return FriendshipEntity(
            id = id,
            otherUserId = otherUid,
            status = uiStatus,
            updatedAt = updatedAt?.toDate()?.time ?: System.currentTimeMillis()
        )
    }
}

@Keep
@IgnoreExtraProperties
data class CloudConversation(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastSenderId: String = "",
    @ServerTimestamp val lastSentAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudDirectMessage(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val senderId: String = "",
    val recipientId: String = "",
    val body: String = "",
    @ServerTimestamp val sentAt: Timestamp? = null
) {
    fun toUiModel(conversationId: String): MessageEntity = MessageEntity(
        id = id,
        conversationId = conversationId,
        senderId = senderId,
        recipientId = recipientId,
        body = body,
        sentAt = sentAt?.toDate()?.time ?: System.currentTimeMillis(),
        isRead = true
    )
}
