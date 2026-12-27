package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudFollow(
    @DocumentId val id: String = "",
    val followerUid: String = "",
    val targetUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudProfileView(
    @DocumentId val id: String = "",
    val viewerUid: String = "",
    val viewerName: String = "",
    val viewerHandle: String = "",
    val viewerAvatarColor: String = "#1E3A5F",
    @ServerTimestamp val viewedAt: Timestamp? = null
) {
    fun toUiModel(): ProfileViewUi = ProfileViewUi(
        viewerUid = viewerUid.ifBlank { id },
        viewerName = viewerName,
        viewerHandle = viewerHandle,
        viewerAvatarColor = viewerAvatarColor,
        viewedAt = viewedAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

data class ProfileViewUi(
    val viewerUid: String,
    val viewerName: String,
    val viewerHandle: String,
    val viewerAvatarColor: String,
    val viewedAt: Long
)

@Keep
@IgnoreExtraProperties
data class CloudStory(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarColor: String = "#1E3A5F",
    val mediaUrl: String = "",
    val mediaType: String = "IMAGE",
    val storagePath: String = "",
    val mimeType: String = "image/jpeg",
    val caption: String = "",
    val songTitle: String = "",
    val songArtist: String = "",
    val songUrl: String = "",
    val songStoragePath: String = "",
    val visibility: String = "PUBLIC",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiModel(): StoryUi = StoryUi(
        id = id,
        authorId = authorId,
        authorName = authorName,
        authorHandle = authorHandle,
        authorAvatarColor = authorAvatarColor,
        mediaUrl = mediaUrl,
        mediaType = if (mediaType.equals("VIDEO", ignoreCase = true)) MediaType.VIDEO else MediaType.IMAGE,
        storagePath = storagePath,
        mimeType = mimeType,
        caption = caption,
        songTitle = songTitle,
        songArtist = songArtist,
        songUrl = songUrl,
        songStoragePath = songStoragePath,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

data class StoryUi(
    val id: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarColor: String,
    val mediaUrl: String,
    val mediaType: MediaType,
    val storagePath: String,
    val mimeType: String,
    val caption: String,
    val songTitle: String,
    val songArtist: String,
    val songUrl: String,
    val songStoragePath: String,
    val createdAt: Long
)

data class StoryGroupUi(
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarColor: String,
    val stories: List<StoryUi>
)

@Keep
@IgnoreExtraProperties
data class CloudCommunity(
    @DocumentId val id: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = "General",
    val creatorId: String = "",
    val creatorName: String = "",
    val coverColorHex: String = "#1E3A5F",
    val visibility: String = "PUBLIC",
    val memberCount: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUiModel(): CommunityUi = CommunityUi(
        id = id,
        name = name,
        description = description,
        category = category,
        creatorId = creatorId,
        creatorName = creatorName,
        coverColorHex = coverColorHex,
        memberCount = memberCount.toInt().coerceAtLeast(0),
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

data class CommunityUi(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val creatorId: String,
    val creatorName: String,
    val coverColorHex: String,
    val memberCount: Int,
    val createdAt: Long
)

@Keep
@IgnoreExtraProperties
data class CloudCommunityMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val communityId: String = "",
    @ServerTimestamp val joinedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCommunityPost(
    @DocumentId val id: String = "",
    val communityId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorAvatarColor: String = "#1E3A5F",
    val title: String = "",
    val content: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiModel(): CommunityPostUi = CommunityPostUi(
        id = id,
        communityId = communityId,
        authorId = authorId,
        authorName = authorName,
        authorHandle = authorHandle,
        authorAvatarColor = authorAvatarColor,
        title = title,
        content = content,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

data class CommunityPostUi(
    val id: String,
    val communityId: String,
    val authorId: String,
    val authorName: String,
    val authorHandle: String,
    val authorAvatarColor: String,
    val title: String,
    val content: String,
    val createdAt: Long
)

enum class NotificationType {
    FOLLOW,
    LIKE,
    COMMENT,
    SHARE,
    DOWNLOAD;

    companion object {
        fun fromString(raw: String?): NotificationType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: LIKE
    }
}

@Keep
@IgnoreExtraProperties
data class CloudNotification(
    @DocumentId val id: String = "",
    val type: String = "LIKE",
    val actorUid: String = "",
    val actorName: String = "",
    val actorHandle: String = "",
    val actorAvatarColor: String = "#1E3A5F",
    val actorAvatarUrl: String = "",
    val targetNoteId: String = "",
    val targetNoteTitle: String = "",
    val isReel: Boolean = false,
    val message: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun toUiModel(): AppNotificationUi = AppNotificationUi(
        id = id,
        type = NotificationType.fromString(type),
        actorUid = actorUid,
        actorName = actorName,
        actorHandle = actorHandle,
        actorAvatarColor = actorAvatarColor,
        actorAvatarUrl = actorAvatarUrl,
        targetNoteId = targetNoteId,
        targetNoteTitle = targetNoteTitle,
        isReel = isReel,
        message = message,
        isRead = read,
        createdAt = createdAt?.toDate()?.time ?: System.currentTimeMillis()
    )
}

data class AppNotificationUi(
    val id: String,
    val type: NotificationType,
    val actorUid: String,
    val actorName: String,
    val actorHandle: String,
    val actorAvatarColor: String,
    val actorAvatarUrl: String = "",
    val targetNoteId: String = "",
    val targetNoteTitle: String = "",
    val isReel: Boolean = false,
    val message: String,
    val isRead: Boolean = false,
    val createdAt: Long
)

