package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AppNotificationUi
import com.example.data.model.CloudCommunity
import com.example.data.model.CloudCommunityMember
import com.example.data.model.CloudCommunityPost
import com.example.data.model.CloudFollow
import com.example.data.model.CloudNotification
import com.example.data.model.CloudProfileView
import com.example.data.model.CloudStory
import com.example.data.model.CommunityPostUi
import com.example.data.model.CommunityUi
import com.example.data.model.MediaType
import com.example.data.model.NotificationType
import com.example.data.model.ProfileViewUi
import com.example.data.model.StoryUi
import com.example.data.model.UserProfileEntity
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val STORY_TTL_MS = 24L * 60L * 60L * 1000L

class SocialFeaturesRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google first.")

    private fun followDocId(followerUid: String, targetUid: String): String =
        "${followerUid}__${targetUid}"

    private fun <T> Flow<T>.logErrors(
        uid: String,
        op: OperationType,
        path: String
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
        throw error
    }

    // --- FOLLOWS ---

    fun observeAllFollows(uid: String): Flow<List<CloudFollow>> =
        db.collection("follows")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudFollow::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .logErrors(uid, OperationType.LIST, "follows")

    suspend fun followUser(targetUid: String): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            require(uid != targetUid) { "You cannot follow yourself" }
            val fid = followDocId(uid, targetUid)
            path = "follows/$fid"
            db.collection("follows").document(fid).set(
                mapOf(
                    "followerUid" to uid,
                    "targetUid" to targetUid,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun unfollowUser(targetUid: String): Result<Unit> {
        var path = "follows"
        return try {
            val uid = requireUserId()
            val fid = followDocId(uid, targetUid)
            path = "follows/$fid"
            db.collection("follows").document(fid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- PROFILE VIEWS ---

    fun observeMyProfileViews(uid: String): Flow<List<ProfileViewUi>> =
        db.collection("users").document(uid).collection("profileViews")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudProfileView::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .sortedByDescending { it.viewedAt }
            }
            .logErrors(uid, OperationType.LIST, "users/$uid/profileViews")

    suspend fun recordProfileView(targetUid: String, viewer: UserProfileEntity): Result<Unit> {
        val path = "users/$targetUid/profileViews/${viewer.uid}"
        return try {
            val uid = requireUserId()
            if (uid == targetUid) return Result.success(Unit)
            db.collection("users").document(targetUid)
                .collection("profileViews").document(uid)
                .set(
                    mapOf(
                        "viewerUid" to uid,
                        "viewerName" to viewer.displayName.take(60),
                        "viewerHandle" to viewer.handle,
                        "viewerAvatarColor" to viewer.avatarColorHex,
                        "viewedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- 24-HOUR STORIES WITH MUSIC ---

    fun generateStoryId(): String = db.collection("stories").document().id

    fun observeActiveStories(uid: String): Flow<List<StoryUi>> =
        db.collection("stories")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap ->
                val cutoff = System.currentTimeMillis() - STORY_TTL_MS
                snap.toObjects(
                    CloudStory::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .filter { it.createdAt >= cutoff }
                    .sortedByDescending { it.createdAt }
            }
            .logErrors(uid, OperationType.LIST, "stories")

    suspend fun createStory(
        storyId: String,
        author: UserProfileEntity,
        mediaUrl: String,
        mediaType: MediaType,
        storagePath: String,
        mimeType: String,
        caption: String,
        songTitle: String,
        songArtist: String,
        songUrl: String,
        songStoragePath: String
    ): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            val uid = requireUserId()
            db.collection("stories").document(storyId).set(
                mapOf(
                    "authorId" to uid,
                    "authorName" to author.displayName.take(60),
                    "authorHandle" to author.handle,
                    "authorAvatarColor" to author.avatarColorHex,
                    "mediaUrl" to mediaUrl.take(1000),
                    "mediaType" to mediaType.name,
                    "storagePath" to storagePath.take(300),
                    "mimeType" to mimeType.take(100),
                    "caption" to caption.trim().take(200),
                    "songTitle" to songTitle.trim().take(100),
                    "songArtist" to songArtist.trim().take(100),
                    "songUrl" to songUrl.take(1000),
                    "songStoragePath" to songStoragePath.take(300),
                    "visibility" to "PUBLIC",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        val path = "stories/$storyId"
        return try {
            requireUserId()
            db.collection("stories").document(storyId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- COMMUNITIES ---

    fun observeCommunities(uid: String): Flow<List<CommunityUi>> =
        db.collection("communities")
            .whereEqualTo("visibility", "PUBLIC")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudCommunity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .sortedByDescending { it.memberCount }
            }
            .logErrors(uid, OperationType.LIST, "communities")

    fun observeCommunityMemberIds(uid: String, communityId: String): Flow<Set<String>> =
        db.collection("communities").document(communityId).collection("members")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudCommunityMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.userId.ifBlank { it.id } }.toSet()
            }
            .logErrors(uid, OperationType.LIST, "communities/$communityId/members")

    fun observeCommunityPosts(uid: String, communityId: String): Flow<List<CommunityPostUi>> =
        db.collection("communities").document(communityId).collection("posts")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudCommunityPost::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .sortedByDescending { it.createdAt }
            }
            .logErrors(uid, OperationType.LIST, "communities/$communityId/posts")

    suspend fun createCommunity(
        creator: UserProfileEntity,
        name: String,
        description: String,
        category: String,
        coverColorHex: String
    ): Result<String> {
        var path = "communities"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            require(cleanName.length in 2..60) { "Community name must be 2–60 characters" }
            val docRef = db.collection("communities").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "description" to description.trim().take(300),
                    "category" to category.trim().take(30).ifBlank { "General" },
                    "creatorId" to uid,
                    "creatorName" to creator.displayName.take(60),
                    "coverColorHex" to coverColorHex,
                    "visibility" to "PUBLIC",
                    "memberCount" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            docRef.collection("members").document(uid).set(
                mapOf(
                    "userId" to uid,
                    "communityId" to docRef.id,
                    "joinedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleJoinCommunity(communityId: String, currentlyMember: Boolean): Result<Boolean> {
        var path = "communities/$communityId/members"
        return try {
            val uid = requireUserId()
            val commRef = db.collection("communities").document(communityId)
            val memRef = commRef.collection("members").document(uid)
            path = memRef.path
            val commSnap = commRef.get().await()
            val currentCount = (commSnap.getLong("memberCount") ?: 0L).coerceAtLeast(0L)

            if (currentlyMember) {
                memRef.delete().await()
                commRef.update(
                    mapOf(
                        "memberCount" to (currentCount - 1L).coerceAtLeast(0L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false)
            } else {
                memRef.set(
                    mapOf(
                        "userId" to uid,
                        "communityId" to communityId,
                        "joinedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                commRef.update(
                    mapOf(
                        "memberCount" to (currentCount + 1L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCommunityPost(
        communityId: String,
        author: UserProfileEntity,
        title: String,
        content: String
    ): Result<Unit> {
        val path = "communities/$communityId/posts"
        return try {
            val uid = requireUserId()
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty() && cleanContent.length <= 3000) {
                "Post content must be 1–3000 characters"
            }
            db.collection("communities").document(communityId)
                .collection("posts").document()
                .set(
                    mapOf(
                        "communityId" to communityId,
                        "authorId" to uid,
                        "authorName" to author.displayName.take(60),
                        "authorHandle" to author.handle,
                        "authorAvatarColor" to author.avatarColorHex,
                        "title" to title.trim().take(120),
                        "content" to cleanContent,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommunityPost(communityId: String, postId: String): Result<Unit> {
        val path = "communities/$communityId/posts/$postId"
        return try {
            requireUserId()
            db.collection("communities").document(communityId)
                .collection("posts").document(postId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- ACTIVITY NOTIFICATIONS (FOLLOW, LIKE, COMMENT, SHARE, DOWNLOAD) ---

    fun observeMyNotifications(uid: String): Flow<List<AppNotificationUi>> =
        db.collection("users").document(uid).collection("notifications")
            .snapshots()
            .map { snap ->
                snap.toObjects(
                    CloudNotification::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .sortedByDescending { it.createdAt }
            }
            .logErrors(uid, OperationType.LIST, "users/$uid/notifications")

    suspend fun sendNotification(
        recipientUid: String,
        actor: UserProfileEntity,
        type: NotificationType,
        message: String,
        targetNoteId: String = "",
        targetNoteTitle: String = "",
        isReel: Boolean = false
    ): Result<Unit> {
        var path = "users/$recipientUid/notifications"
        return try {
            val uid = requireUserId()
            if (recipientUid.isBlank() || recipientUid == uid) return Result.success(Unit)
            val docRef = db.collection("users").document(recipientUid)
                .collection("notifications").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "type" to type.name,
                    "actorUid" to uid,
                    "actorName" to actor.displayName.take(60).ifBlank { "Member" },
                    "actorHandle" to actor.handle.lowercase().ifBlank { "member" },
                    "actorAvatarColor" to actor.avatarColorHex.ifBlank { "#1E3A5F" },
                    "actorAvatarUrl" to actor.avatarUrl.take(1000),
                    "targetNoteId" to targetNoteId.take(128),
                    "targetNoteTitle" to targetNoteTitle.trim().take(120),
                    "isReel" to isReel,
                    "message" to message.trim().take(240).ifBlank { type.name.lowercase() },
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        var path = "users/notifications/$notifId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notifId"
            db.collection("users").document(uid)
                .collection("notifications").document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(unreadIds: List<String>): Result<Unit> {
        var path = "users/notifications"
        return try {
            val uid = requireUserId()
            if (unreadIds.isEmpty()) return Result.success(Unit)
            path = "users/$uid/notifications"
            val batch = db.batch()
            unreadIds.take(200).forEach { id ->
                val ref = db.collection("users").document(uid)
                    .collection("notifications").document(id)
                batch.update(ref, "read", true)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        var path = "users/notifications/$notifId"
        return try {
            val uid = requireUserId()
            path = "users/$uid/notifications/$notifId"
            db.collection("users").document(uid)
                .collection("notifications").document(notifId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
