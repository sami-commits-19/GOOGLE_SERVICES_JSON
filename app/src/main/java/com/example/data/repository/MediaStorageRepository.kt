package com.example.data.repository

import android.content.Context
import android.webkit.MimeTypeMap
import com.example.data.model.CloudMediaItem
import com.example.data.model.MediaType
import com.example.data.model.PendingMedia
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.StorageException
import com.google.firebase.storage.StorageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class MediaStorageRepository(
    private val context: Context,
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    suspend fun uploadNoteMedia(
        uid: String,
        noteId: String,
        items: List<PendingMedia>,
        onProgress: (Float) -> Unit
    ): Result<List<CloudMediaItem>> {
        if (items.isEmpty()) return Result.success(emptyList())
        val uploaded = mutableListOf<CloudMediaItem>()
        return try {
            val total = items.size.toFloat()
            items.forEachIndexed { index, item ->
                val resolvedMime = item.mimeType.ifBlank {
                    context.contentResolver.getType(item.uri)
                        ?: if (item.type == MediaType.VIDEO) "video/mp4" else "image/jpeg"
                }
                val ext = MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(resolvedMime)
                    ?.takeIf { it.isNotBlank() }
                    ?: if (item.type == MediaType.VIDEO) "mp4" else "jpg"

                val storagePath = "media/$uid/$noteId/${item.id}.$ext"
                val ref = storage.reference.child(storagePath)
                val metadata = StorageMetadata.Builder()
                    .setContentType(resolvedMime)
                    .build()

                val uploadTask = ref.putFile(item.uri, metadata)
                uploadTask.addOnProgressListener { snapshot ->
                    val fileFraction = if (snapshot.totalByteCount > 0L) {
                        snapshot.bytesTransferred.toFloat() / snapshot.totalByteCount.toFloat()
                    } else 0f
                    onProgress(((index + fileFraction) / total).coerceIn(0f, 1f))
                }
                uploadTask.await()
                val downloadUrl = ref.downloadUrl.await().toString()
                uploaded.add(
                    CloudMediaItem(
                        url = downloadUrl,
                        type = item.type.name,
                        storagePath = storagePath,
                        mimeType = resolvedMime
                    )
                )
                onProgress(((index + 1f) / total).coerceIn(0f, 1f))
            }
            Result.success(uploaded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Best-effort cleanup of already uploaded files from this failed attempt
            deleteMediaItems(uploaded)
            val friendly = when (e) {
                is StorageException -> when (e.errorCode) {
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND ->
                        "Firebase Storage is not enabled yet. Enable Storage in Firebase Console and paste storage.rules to upload photos & videos."
                    StorageException.ERROR_NOT_AUTHORIZED,
                    StorageException.ERROR_NOT_AUTHENTICATED ->
                        "Upload blocked by Storage rules. Make sure storage.rules is pasted in Firebase Console and you are signed in."
                    StorageException.ERROR_QUOTA_EXCEEDED ->
                        "Storage quota exceeded. Try a smaller photo or video."
                    else -> e.localizedMessage ?: "Failed to upload media to Firebase Storage."
                }
                else -> e.localizedMessage ?: "Failed to upload media. Enable Firebase Storage in Console if needed."
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun deleteMediaItems(items: List<CloudMediaItem>) {
        for (item in items) {
            deleteStoragePath(item.storagePath)
        }
    }

    suspend fun uploadPostSongAudio(
        uid: String,
        noteId: String,
        audioUri: android.net.Uri,
        audioMime: String?
    ): Result<Pair<String, String>> {
        return try {
            val resolvedAudioMime = audioMime?.takeIf { it.startsWith("audio/") }
                ?: context.contentResolver.getType(audioUri)?.takeIf { it.startsWith("audio/") }
                ?: "audio/mpeg"
            val ext = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(resolvedAudioMime)
                ?.takeIf { it.isNotBlank() } ?: "mp3"
            val songPath = "media/$uid/$noteId/song_${System.currentTimeMillis()}.$ext"
            val ref = storage.reference.child(songPath)
            ref.putFile(
                audioUri,
                StorageMetadata.Builder().setContentType(resolvedAudioMime).build()
            ).await()
            val url = ref.downloadUrl.await().toString()
            Result.success(url to songPath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = when (e) {
                is StorageException -> when (e.errorCode) {
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND ->
                        "Firebase Storage is not enabled yet. Enable Storage and paste storage.rules to upload songs."
                    StorageException.ERROR_NOT_AUTHORIZED,
                    StorageException.ERROR_NOT_AUTHENTICATED ->
                        "Song upload blocked by Storage rules. Paste updated storage.rules in Firebase Console."
                    else -> e.localizedMessage ?: "Song upload failed."
                }
                else -> e.localizedMessage ?: "Song upload failed."
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun uploadStoryAssets(
        uid: String,
        storyId: String,
        mediaUri: android.net.Uri,
        mediaType: MediaType,
        mediaMime: String,
        audioUri: android.net.Uri?,
        audioMime: String?,
        onProgress: (Float) -> Unit
    ): Result<StoryUploadResult> {
        val uploadedPaths = mutableListOf<String>()
        return try {
            val totalParts = if (audioUri != null) 2f else 1f
            val resolvedMediaMime = mediaMime.ifBlank {
                context.contentResolver.getType(mediaUri)
                    ?: if (mediaType == MediaType.VIDEO) "video/mp4" else "image/jpeg"
            }
            val mediaExt = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(resolvedMediaMime)
                ?.takeIf { it.isNotBlank() }
                ?: if (mediaType == MediaType.VIDEO) "mp4" else "jpg"
            val mediaPath = "stories/$uid/$storyId/media.$mediaExt"
            val mediaRef = storage.reference.child(mediaPath)
            val mediaTask = mediaRef.putFile(
                mediaUri,
                StorageMetadata.Builder().setContentType(resolvedMediaMime).build()
            )
            mediaTask.addOnProgressListener { snap ->
                val part = if (snap.totalByteCount > 0L) {
                    snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                } else 0f
                onProgress((part / totalParts).coerceIn(0f, 1f))
            }
            mediaTask.await()
            uploadedPaths.add(mediaPath)
            val mediaUrl = mediaRef.downloadUrl.await().toString()

            var songUrl = ""
            var songPath = ""
            if (audioUri != null) {
                val resolvedAudioMime = audioMime?.takeIf { it.startsWith("audio/") }
                    ?: context.contentResolver.getType(audioUri)?.takeIf { it.startsWith("audio/") }
                    ?: "audio/mpeg"
                val audioExt = MimeTypeMap.getSingleton()
                    .getExtensionFromMimeType(resolvedAudioMime)
                    ?.takeIf { it.isNotBlank() } ?: "mp3"
                songPath = "stories/$uid/$storyId/audio.$audioExt"
                val audioRef = storage.reference.child(songPath)
                val audioTask = audioRef.putFile(
                    audioUri,
                    StorageMetadata.Builder().setContentType(resolvedAudioMime).build()
                )
                audioTask.addOnProgressListener { snap ->
                    val part = if (snap.totalByteCount > 0L) {
                        snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                    } else 0f
                    onProgress(((1f + part) / totalParts).coerceIn(0f, 1f))
                }
                audioTask.await()
                uploadedPaths.add(songPath)
                songUrl = audioRef.downloadUrl.await().toString()
            }

            onProgress(1f)
            Result.success(
                StoryUploadResult(
                    mediaUrl = mediaUrl,
                    mediaStoragePath = mediaPath,
                    mediaMimeType = resolvedMediaMime,
                    songUrl = songUrl,
                    songStoragePath = songPath
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            uploadedPaths.forEach { deleteStoragePath(it) }
            val friendly = when (e) {
                is StorageException -> when (e.errorCode) {
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND ->
                        "Firebase Storage is not enabled yet. Enable Storage in Firebase Console and paste storage.rules to share stories & music."
                    StorageException.ERROR_NOT_AUTHORIZED,
                    StorageException.ERROR_NOT_AUTHENTICATED ->
                        "Upload blocked by Storage rules. Paste the updated storage.rules in Firebase Console."
                    else -> e.localizedMessage ?: "Story upload failed."
                }
                else -> e.localizedMessage ?: "Story upload failed."
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun uploadProfileAvatar(
        uid: String,
        imageUri: android.net.Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<Pair<String, String>> {
        return try {
            val resolvedMime = context.contentResolver.getType(imageUri)
                ?.takeIf { it.startsWith("image/") }
                ?: "image/jpeg"
            val ext = MimeTypeMap.getSingleton()
                .getExtensionFromMimeType(resolvedMime)
                ?.takeIf { it.isNotBlank() } ?: "jpg"
            val storagePath = "avatars/$uid/profile_${System.currentTimeMillis()}.$ext"
            val ref = storage.reference.child(storagePath)
            val task = ref.putFile(
                imageUri,
                StorageMetadata.Builder().setContentType(resolvedMime).build()
            )
            task.addOnProgressListener { snap ->
                val part = if (snap.totalByteCount > 0L) {
                    snap.bytesTransferred.toFloat() / snap.totalByteCount.toFloat()
                } else 0f
                onProgress(part.coerceIn(0f, 1f))
            }
            task.await()
            val downloadUrl = ref.downloadUrl.await().toString()
            onProgress(1f)
            Result.success(downloadUrl to storagePath)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val friendly = when (e) {
                is StorageException -> when (e.errorCode) {
                    StorageException.ERROR_BUCKET_NOT_FOUND,
                    StorageException.ERROR_PROJECT_NOT_FOUND,
                    StorageException.ERROR_OBJECT_NOT_FOUND ->
                        "Firebase Storage is not enabled yet. Enable Storage in Firebase Console and paste storage.rules to upload a profile photo."
                    StorageException.ERROR_NOT_AUTHORIZED,
                    StorageException.ERROR_NOT_AUTHENTICATED ->
                        "Photo upload blocked by Storage rules. Paste the updated storage.rules in Firebase Console."
                    else -> e.localizedMessage ?: "Profile photo upload failed."
                }
                else -> e.localizedMessage ?: "Profile photo upload failed."
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun deleteStoragePath(path: String) {
        if (path.isBlank()) return
        try {
            storage.reference.child(path).delete().await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Best-effort cleanup only
        }
    }
}

data class StoryUploadResult(
    val mediaUrl: String,
    val mediaStoragePath: String,
    val mediaMimeType: String,
    val songUrl: String,
    val songStoragePath: String
)
