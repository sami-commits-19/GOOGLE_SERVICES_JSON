package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CloudBookmark
import com.example.data.model.CloudComment
import com.example.data.model.CloudConversation
import com.example.data.model.CloudDirectMessage
import com.example.data.model.CloudFriendship
import com.example.data.model.CloudNote
import com.example.data.model.CloudUserProfile
import com.example.data.model.CommentEntity
import com.example.data.model.FriendshipEntity
import com.example.data.model.MessageEntity
import com.example.data.model.NoteVisibility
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FirestoreNoteCircleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun pairId(uidA: String, uidB: String): String =
        if (uidA < uidB) "${uidA}__${uidB}" else "${uidB}__${uidA}"

    private fun sortedMembers(uidA: String, uidB: String): List<String> =
        listOf(uidA, uidB).sorted()

    private fun <T> Flow<T>.logFirestoreErrors(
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

    fun observeMyProfile(uid: String): Flow<CloudUserProfile?> =
        db.collection("profiles").document(uid)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .logFirestoreErrors(uid, OperationType.GET, "profiles/$uid")

    fun observePublicProfiles(uid: String): Flow<List<UserProfileEntity>> =
        db.collection("profiles")
            .whereEqualTo("profileVisibility", "PUBLIC")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel(uid) }
                    .sortedBy { it.displayName.lowercase() }
            }
            .logFirestoreErrors(uid, OperationType.LIST, "profiles")

    fun observeVisibleNotes(uid: String): Flow<List<CloudNote>> {
        val publicFlow = db.collection("notes")
            .whereEqualTo("visibility", NoteVisibility.PUBLIC.name)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudNote::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .logFirestoreErrors(uid, OperationType.LIST, "notes(public)")

        val sharedWithMeFlow = db.collection("notes")
            .whereArrayContains("allowedUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudNote::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .logFirestoreErrors(uid, OperationType.LIST, "notes(allowedUids)")

        return combine(publicFlow, sharedWithMeFlow) { pub, shared ->
            (pub + shared)
                .distinctBy { it.id }
                .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    fun observeNote(uid: String, noteId: String): Flow<CloudNote?> =
        db.collection("notes").document(noteId)
            .snapshots()
            .map { snapshot ->
                if (!snapshot.exists()) null
                else snapshot.toObject(
                    CloudNote::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .logFirestoreErrors(uid, OperationType.GET, "notes/$noteId")

    fun observeIsLiked(uid: String, noteId: String): Flow<Boolean> =
        db.collection("notes").document(noteId).collection("likes").document(uid)
            .snapshots()
            .map { it.exists() }
            .logFirestoreErrors(uid, OperationType.GET, "notes/$noteId/likes/$uid")

    fun observeComments(uid: String, noteId: String): Flow<List<CommentEntity>> =
        db.collection("notes").document(noteId).collection("comments")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudComment::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.toUiModel() }
                    .sortedBy { it.createdAt }
            }
            .logFirestoreErrors(uid, OperationType.LIST, "notes/$noteId/comments")

    fun observeBookmarks(uid: String): Flow<Set<String>> =
        db.collection("users").document(uid).collection("bookmarks")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudBookmark::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).map { it.noteId.ifBlank { it.id } }.toSet()
            }
            .logFirestoreErrors(uid, OperationType.LIST, "users/$uid/bookmarks")

    fun observeFriendships(uid: String): Flow<List<FriendshipEntity>> =
        db.collection("friendships")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudFriendship::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).mapNotNull { it.toUiModel(uid) }
                    .sortedByDescending { it.updatedAt }
            }
            .logFirestoreErrors(uid, OperationType.LIST, "friendships")

    fun observeConversations(uid: String): Flow<List<CloudConversation>> =
        db.collection("conversations")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    CloudConversation::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedByDescending { it.lastSentAt?.toDate()?.time ?: 0L }
            }
            .logFirestoreErrors(uid, OperationType.LIST, "conversations")

    fun observeMessages(uid: String, otherUid: String): Flow<List<MessageEntity>> = flow {
        val cid = pairId(uid, otherUid)
        val path = "conversations/$cid/messages"
        emitAll(
            db.collection("conversations").document(cid).collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudDirectMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toUiModel(cid) }
                        .sortedBy { it.sentAt }
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    // --- MUTATIONS (all returning Result<T>, rethrowing CancellationException) ---

    suspend fun saveProfile(
        displayName: String,
        rawHandle: String,
        bio: String,
        avatarColorHex: String,
        nickname: String = "",
        city: String = "",
        avatarUrl: String = "",
        avatarStoragePath: String = ""
    ): Result<CloudUserProfile> {
        var path = "profiles"
        return try {
            val uid = requireUserId()
            path = "profiles/$uid"
            val cleanName = displayName.trim()
            val cleanHandle = rawHandle.trim().lowercase().removePrefix("@")
                .replace(Regex("[^a-z0-9_]"), "")
            val cleanBio = bio.trim().take(160)
            val cleanNickname = nickname.trim().take(30)
            val cleanCity = city.trim().take(60)
            val cleanAvatarUrl = avatarUrl.trim().take(1000)
            val cleanAvatarPath = avatarStoragePath.trim().take(300)
            require(cleanName.length in 1..60) { "Full name must be 1–60 characters" }
            require(cleanHandle.length in 3..20) { "Username needs 3–20 letters, numbers, or underscores" }

            val profileRef = db.collection("profiles").document(uid)
            val existingSnap = profileRef.get().await()
            val existingProfile = if (existingSnap.exists()) {
                existingSnap.toObject(
                    CloudUserProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null

            val oldHandle = existingProfile?.handle
            if (oldHandle != cleanHandle) {
                val handleRef = db.collection("handles").document(cleanHandle)
                val handleSnap = handleRef.get().await()
                if (handleSnap.exists() && handleSnap.getString("uid") != uid) {
                    return Result.failure(IllegalArgumentException("@$cleanHandle is already taken"))
                }
                if (!handleSnap.exists()) {
                    handleRef.set(
                        mapOf(
                            "uid" to uid,
                            "createdAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }

            if (existingProfile == null) {
                profileRef.set(
                    mapOf(
                        "uid" to uid,
                        "handle" to cleanHandle,
                        "displayName" to cleanName,
                        "nickname" to cleanNickname,
                        "city" to cleanCity,
                        "avatarUrl" to cleanAvatarUrl,
                        "avatarStoragePath" to cleanAvatarPath,
                        "bio" to cleanBio,
                        "avatarColorHex" to avatarColorHex,
                        "profileVisibility" to "PUBLIC",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                profileRef.update(
                    mapOf(
                        "handle" to cleanHandle,
                        "displayName" to cleanName,
                        "nickname" to cleanNickname,
                        "city" to cleanCity,
                        "avatarUrl" to cleanAvatarUrl.ifBlank { existingProfile.avatarUrl },
                        "avatarStoragePath" to cleanAvatarPath.ifBlank { existingProfile.avatarStoragePath },
                        "bio" to cleanBio,
                        "avatarColorHex" to avatarColorHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                if (!oldHandle.isNullOrBlank() && oldHandle != cleanHandle) {
                    try {
                        db.collection("handles").document(oldHandle).delete().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: Exception) {
                        // Ignore non-critical cleanup errors
                    }
                }
            }

            val updatedSnap = profileRef.get().await()
            val saved = updatedSnap.toObject(
                CloudUserProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: CloudUserProfile(
                uid = uid,
                handle = cleanHandle,
                displayName = cleanName,
                nickname = cleanNickname,
                city = cleanCity,
                avatarUrl = cleanAvatarUrl,
                avatarStoragePath = cleanAvatarPath,
                bio = cleanBio,
                avatarColorHex = avatarColorHex
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun generateNoteId(): String = db.collection("notes").document().id

    suspend fun saveNote(
        editingNoteId: String?,
        targetNoteId: String? = null,
        authorProfile: UserProfileEntity,
        title: String,
        content: String,
        category: String,
        paperStyle: String,
        visibility: String,
        friendUids: List<String>,
        mediaItems: List<com.example.data.model.CloudMediaItem> = emptyList(),
        songTitle: String = "",
        songArtist: String = "",
        songUrl: String = "",
        songStoragePath: String = "",
        isReel: Boolean = false
    ): Result<Unit> {
        var path = "notes"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            val cleanContent = content.trim()
            require(cleanContent.isNotEmpty() && cleanContent.length <= 4000) {
                "Note content must be 1–4000 characters"
            }
            val cleanSongTitle = songTitle.trim().take(100)
            val cleanSongArtist = songArtist.trim().take(100)
            val cleanSongUrl = songUrl.trim().take(1000)
            val cleanSongPath = songStoragePath.trim().take(300)

            val allowedUids = (listOf(uid) + friendUids).distinct().take(100)
            val mediaMaps = mediaItems.take(com.example.data.model.MAX_MEDIA_PER_NOTE)
                .map { it.toFirestoreMap() }

            if (editingNoteId == null) {
                val docRef = if (!targetNoteId.isNullOrBlank()) {
                    db.collection("notes").document(targetNoteId)
                } else {
                    db.collection("notes").document()
                }
                path = docRef.path
                val payload = mutableMapOf<String, Any>(
                    "authorId" to uid,
                    "authorName" to authorProfile.displayName.take(60),
                    "authorHandle" to authorProfile.handle,
                    "authorAvatarColor" to authorProfile.avatarColorHex,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "category" to category,
                    "paperStyle" to paperStyle,
                    "visibility" to visibility,
                    "allowedUids" to allowedUids,
                    "songTitle" to cleanSongTitle,
                    "songArtist" to cleanSongArtist,
                    "songUrl" to cleanSongUrl,
                    "songStoragePath" to cleanSongPath,
                    "isReel" to isReel,
                    "viewCount" to 0L,
                    "likeCount" to 0L,
                    "commentCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (mediaMaps.isNotEmpty()) {
                    payload["mediaItems"] = mediaMaps
                }
                docRef.set(payload).await()
            } else {
                val docRef = db.collection("notes").document(editingNoteId)
                path = docRef.path
                docRef.update(
                    mapOf(
                        "title" to cleanTitle,
                        "content" to cleanContent,
                        "category" to category,
                        "paperStyle" to paperStyle,
                        "visibility" to visibility,
                        "allowedUids" to allowedUids,
                        "mediaItems" to mediaMaps,
                        "songTitle" to cleanSongTitle,
                        "songArtist" to cleanSongArtist,
                        "songUrl" to cleanSongUrl,
                        "songStoragePath" to cleanSongPath,
                        "isReel" to isReel,
                        "authorName" to authorProfile.displayName.take(60),
                        "authorHandle" to authorProfile.handle,
                        "authorAvatarColor" to authorProfile.avatarColorHex,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementViewCount(noteId: String): Result<Unit> {
        val path = "notes/$noteId"
        return try {
            requireUserId()
            val noteRef = db.collection("notes").document(noteId)
            val snap = noteRef.get().await()
            if (!snap.exists()) return Result.success(Unit)
            val nextViews = (snap.getLong("viewCount") ?: 0L).coerceAtLeast(0L) + 1L
            noteRef.update(
                mapOf(
                    "viewCount" to nextViews,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val path = "notes/$noteId"
        return try {
            requireUserId()
            db.collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleLike(noteId: String): Result<Boolean> {
        var path = "notes/$noteId/likes"
        return try {
            val uid = requireUserId()
            val noteRef = db.collection("notes").document(noteId)
            val likeRef = noteRef.collection("likes").document(uid)
            path = likeRef.path

            val likeSnap = likeRef.get().await()
            val noteSnap = noteRef.get().await()
            val currentCount = (noteSnap.getLong("likeCount") ?: 0L).coerceAtLeast(0L)

            if (likeSnap.exists()) {
                likeRef.delete().await()
                val nextCount = (currentCount - 1L).coerceAtLeast(0L)
                noteRef.update(
                    mapOf(
                        "likeCount" to nextCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(false)
            } else {
                likeRef.set(
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                noteRef.update(
                    mapOf(
                        "likeCount" to (currentCount + 1L),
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

    suspend fun toggleBookmark(noteId: String, currentlySaved: Boolean): Result<Unit> {
        var path = "users/bookmarks/$noteId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(noteId)
            path = ref.path
            if (currentlySaved) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "noteId" to noteId,
                        "savedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addComment(
        noteId: String,
        authorProfile: UserProfileEntity,
        body: String
    ): Result<Unit> {
        var path = "notes/$noteId/comments"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty() && cleanBody.length <= 1000) {
                "Comment must be 1–1000 characters"
            }

            val noteRef = db.collection("notes").document(noteId)
            val commentRef = noteRef.collection("comments").document()
            path = commentRef.path

            val noteSnap = noteRef.get().await()
            val currentCount = (noteSnap.getLong("commentCount") ?: 0L).coerceAtLeast(0L)

            commentRef.set(
                mapOf(
                    "noteId" to noteId,
                    "authorId" to uid,
                    "authorName" to authorProfile.displayName.take(60),
                    "authorHandle" to authorProfile.handle,
                    "authorAvatarColor" to authorProfile.avatarColorHex,
                    "body" to cleanBody,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()

            noteRef.update(
                mapOf(
                    "commentCount" to (currentCount + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun sendFriendRequest(otherUserId: String): Result<Unit> {
        var path = "friendships"
        return try {
            val uid = requireUserId()
            val fid = pairId(uid, otherUserId)
            path = "friendships/$fid"
            db.collection("friendships").document(fid).set(
                mapOf(
                    "memberUids" to sortedMembers(uid, otherUserId),
                    "requesterId" to uid,
                    "status" to "PENDING",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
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

    suspend fun acceptFriendRequest(otherUserId: String): Result<Unit> {
        var path = "friendships"
        return try {
            val uid = requireUserId()
            val fid = pairId(uid, otherUserId)
            path = "friendships/$fid"
            db.collection("friendships").document(fid).update(
                mapOf(
                    "status" to "ACCEPTED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeFriendship(otherUserId: String): Result<Unit> {
        var path = "friendships"
        return try {
            val uid = requireUserId()
            val fid = pairId(uid, otherUserId)
            path = "friendships/$fid"
            db.collection("friendships").document(fid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(recipientId: String, body: String): Result<Unit> {
        var path = "conversations"
        return try {
            val uid = requireUserId()
            val cleanBody = body.trim()
            require(cleanBody.isNotEmpty() && cleanBody.length <= 2000) {
                "Message must be 1–2000 characters"
            }

            val cid = pairId(uid, recipientId)
            val members = sortedMembers(uid, recipientId)
            val convRef = db.collection("conversations").document(cid)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path

            val convSnap = convRef.get().await()
            if (!convSnap.exists()) {
                convRef.set(
                    mapOf(
                        "memberUids" to members,
                        "lastMessageText" to cleanBody,
                        "lastSenderId" to uid,
                        "lastSentAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                convRef.update(
                    mapOf(
                        "lastMessageText" to cleanBody,
                        "lastSenderId" to uid,
                        "lastSentAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            msgRef.set(
                mapOf(
                    "memberUids" to members,
                    "senderId" to uid,
                    "recipientId" to recipientId,
                    "body" to cleanBody,
                    "sentAt" to FieldValue.serverTimestamp()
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
}
