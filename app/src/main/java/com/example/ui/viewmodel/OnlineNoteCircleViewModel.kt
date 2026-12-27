package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.CommentEntity
import com.example.data.model.ConversationPreview
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MAX_MEDIA_PER_NOTE
import com.example.data.model.MediaItemUi
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.PendingMedia
import com.example.data.model.UserProfileEntity
import com.example.data.repository.FirestoreNoteCircleRepository
import com.example.data.repository.MediaStorageRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OnlineUiState(
    val isReady: Boolean = false,
    val errorMessage: String? = null,
    val currentUser: UserProfileEntity? = null,
    val allUsers: List<UserProfileEntity> = emptyList(),
    val allNotes: List<NoteEntity> = emptyList(),
    val mediaByNoteId: Map<String, List<MediaItemUi>> = emptyMap(),
    val friendships: Map<String, FriendshipEntity> = emptyMap(),
    val conversations: List<ConversationPreview> = emptyList(),
    val unreadMessagesTotal: Int = 0,
    val pendingRequestsCount: Int = 0
)

class OnlineNoteCircleViewModel(
    private val repository: FirestoreNoteCircleRepository,
    val currentUserId: String,
    private val mediaStorage: MediaStorageRepository? = null
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _backStack = MutableStateFlow<List<ScreenRoute>>(emptyList())
    val backStack: StateFlow<List<ScreenRoute>> = _backStack.asStateFlow()

    private val _selectedFilter = MutableStateFlow("For You")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _feedSearchQuery = MutableStateFlow("")
    val feedSearchQuery: StateFlow<String> = _feedSearchQuery.asStateFlow()

    private val _peopleSearchQuery = MutableStateFlow("")
    val peopleSearchQuery: StateFlow<String> = _peopleSearchQuery.asStateFlow()

    private val _likedNoteIds = MutableStateFlow<Set<String>>(emptySet())
    private val viewedNoteIds = mutableSetOf<String>()

    private val _uploadProgress = MutableStateFlow<Float?>(null)
    val uploadProgress: StateFlow<Float?> = _uploadProgress.asStateFlow()

    private val _activeVideoKey = MutableStateFlow<String?>(null)
    val activeVideoKey: StateFlow<String?> = _activeVideoKey.asStateFlow()

    private val _dismissedSuggestionIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedSuggestionIds: StateFlow<Set<String>> = _dismissedSuggestionIds.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    private val profilesFlow = combine(
        repository.observeMyProfile(currentUserId),
        repository.observePublicProfiles(currentUserId)
    ) { myCloudProfile, publicProfiles ->
        val me = myCloudProfile?.toUiModel(currentUserId)
        val mergedUsers = if (me != null) {
            (listOf(me) + publicProfiles).distinctBy { it.uid }
        } else {
            publicProfiles
        }
        me to mergedUsers
    }

    private val notesAndBookmarksFlow = combine(
        repository.observeVisibleNotes(currentUserId),
        repository.observeBookmarks(currentUserId),
        _likedNoteIds
    ) { cloudNotes, bookmarks, likedIds ->
        val notes = cloudNotes.map { note ->
            note.toUiModel(
                liked = note.id in likedIds,
                bookmarked = note.id in bookmarks
            )
        }
        val mediaMap = cloudNotes
            .filter { it.mediaItems.isNotEmpty() }
            .associate { cloud -> cloud.id to cloud.mediaItems.map { it.toUiModel() } }
        notes to mediaMap
    }

    val uiState: StateFlow<OnlineUiState> = combine(
        profilesFlow,
        notesAndBookmarksFlow,
        repository.observeFriendships(currentUserId),
        repository.observeConversations(currentUserId)
    ) { (me, users), (notes, mediaMap), friendships, conversations ->
        val userMap = users.associateBy { it.uid }
        val friendshipMap = friendships.associateBy { it.otherUserId }
        val previews = conversations.mapNotNull { convo ->
            val otherId = convo.memberUids.firstOrNull { it != currentUserId } ?: return@mapNotNull null
            val otherUser = userMap[otherId] ?: return@mapNotNull null
            val lastMsg = MessageEntity(
                id = convo.id,
                conversationId = convo.id,
                senderId = convo.lastSenderId,
                recipientId = if (convo.lastSenderId == currentUserId) otherId else currentUserId,
                body = convo.lastMessageText,
                sentAt = convo.lastSentAt?.toDate()?.time ?: System.currentTimeMillis(),
                isRead = true
            )
            ConversationPreview(otherUser = otherUser, lastMessage = lastMsg, unreadCount = 0)
        }
        val pendingCount = friendships.count { it.status == FriendshipStatus.REQUEST_RECEIVED.name }

        OnlineUiState(
            isReady = true,
            errorMessage = null,
            currentUser = me,
            allUsers = users,
            allNotes = notes,
            mediaByNoteId = mediaMap,
            friendships = friendshipMap,
            conversations = previews,
            unreadMessagesTotal = 0,
            pendingRequestsCount = pendingCount
        )
    }.catch { error ->
        val root = error.unwrapFirestoreError()
        Log.w(TAG, "Error observing online state", root)
        emit(
            OnlineUiState(
                isReady = true,
                errorMessage = root.localizedMessage ?: "Failed to sync with Social World cloud"
            )
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = OnlineUiState(isReady = false)
    )

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
    }

    fun openRoute(route: ScreenRoute) {
        _backStack.value = _backStack.value + route
    }

    fun popRoute(): Boolean {
        val current = _backStack.value
        if (current.isEmpty()) return false
        _backStack.value = current.dropLast(1)
        return true
    }

    fun setFeedFilter(filter: String) {
        _selectedFilter.value = filter
    }

    fun setFeedSearchQuery(query: String) {
        _feedSearchQuery.value = query
    }

    fun setPeopleSearchQuery(query: String) {
        _peopleSearchQuery.value = query
    }

    fun setActiveVideoKey(key: String?) {
        _activeVideoKey.value = key
    }

    fun observeNoteDetail(noteId: String): Flow<NoteEntity?> = combine(
        repository.observeNote(currentUserId, noteId),
        repository.observeIsLiked(currentUserId, noteId),
        repository.observeBookmarks(currentUserId)
    ) { note, isLiked, bookmarks ->
        if (isLiked) _likedNoteIds.update { it + noteId }
        else _likedNoteIds.update { it - noteId }
        note?.toUiModel(liked = isLiked, bookmarked = noteId in bookmarks)
    }.catch { error ->
        val root = error.unwrapFirestoreError()
        Log.w(TAG, "Error observing note $noteId", root)
        emit(null)
    }

    fun observeComments(noteId: String): Flow<List<CommentEntity>> =
        repository.observeComments(currentUserId, noteId)
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing comments for $noteId", root)
                emit(emptyList())
            }

    fun observeUser(uid: String): Flow<UserProfileEntity?> =
        uiState.map { state -> state.allUsers.firstOrNull { it.uid == uid } }

    fun observeConversation(otherUid: String): Flow<List<MessageEntity>> =
        repository.observeMessages(currentUserId, otherUid)
            .catch { error ->
                val root = error.unwrapFirestoreError()
                Log.w(TAG, "Error observing messages with $otherUid", root)
                emit(emptyList())
            }

    fun dismissSuggestion(uid: String) {
        _dismissedSuggestionIds.update { it + uid }
    }

    fun saveProfile(
        displayName: String,
        handle: String,
        bio: String,
        avatarColorHex: String,
        nickname: String = "",
        city: String = "",
        avatarImageUri: android.net.Uri? = null,
        onResult: (Result<UserProfileEntity>) -> Unit
    ) {
        viewModelScope.launch {
            var uploadedUrl = ""
            var uploadedPath = ""
            if (avatarImageUri != null) {
                val storage = mediaStorage
                if (storage != null) {
                    val uploadRes = storage.uploadProfileAvatar(currentUserId, avatarImageUri)
                    if (uploadRes.isSuccess) {
                        val (url, path) = uploadRes.getOrThrow()
                        uploadedUrl = url
                        uploadedPath = path
                    } else {
                        _toastMessage.tryEmit(
                            uploadRes.exceptionOrNull()?.message
                                ?: "Photo upload skipped — profile saved with badge color."
                        )
                    }
                }
            }
            val result = repository.saveProfile(
                displayName = displayName,
                rawHandle = handle,
                bio = bio,
                avatarColorHex = avatarColorHex,
                nickname = nickname,
                city = city,
                avatarUrl = uploadedUrl,
                avatarStoragePath = uploadedPath
            )
            result.onSuccess {
                _toastMessage.tryEmit("Profile saved as @${it.handle}")
                onResult(Result.success(it.toUiModel(currentUserId)))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun saveNote(
        editingNoteId: String?,
        title: String,
        content: String,
        category: String,
        paperStyle: String,
        visibility: String,
        keptExistingMedia: List<MediaItemUi> = emptyList(),
        pendingMedia: List<PendingMedia> = emptyList(),
        songTitle: String = "",
        songArtist: String = "",
        songAudioUri: android.net.Uri? = null,
        songAudioMime: String? = null,
        songAudioUrl: String = "",
        existingSongStoragePath: String = "",
        isReel: Boolean = false,
        onResult: (Result<Unit>) -> Unit
    ) {
        val me = uiState.value.currentUser
        if (me == null) {
            onResult(Result.failure(IllegalStateException("Create your profile ID first")))
            return
        }
        val friendUids = uiState.value.friendships
            .filterValues { it.status == FriendshipStatus.FRIEND.name }
            .keys
            .toList()

        viewModelScope.launch {
            val targetNoteId = editingNoteId ?: repository.generateNoteId()
            val newlyUploaded = if (pendingMedia.isNotEmpty()) {
                val storage = mediaStorage
                if (storage == null) {
                    val err = IllegalStateException("Media storage is not configured.")
                    onResult(Result.failure(err))
                    return@launch
                }
                _uploadProgress.value = 0f
                val uploadRes = storage.uploadNoteMedia(
                    uid = currentUserId,
                    noteId = targetNoteId,
                    items = pendingMedia.take((MAX_MEDIA_PER_NOTE - keptExistingMedia.size).coerceAtLeast(0)),
                    onProgress = { progress -> _uploadProgress.value = progress }
                )
                _uploadProgress.value = null
                if (uploadRes.isFailure) {
                    onResult(Result.failure(uploadRes.exceptionOrNull() ?: IllegalStateException("Upload failed")))
                    return@launch
                }
                uploadRes.getOrDefault(emptyList())
            } else {
                emptyList()
            }

            var finalSongUrl = songAudioUrl.trim()
            var finalSongPath = existingSongStoragePath.trim()
            if (songAudioUri != null) {
                val storage = mediaStorage
                if (storage != null) {
                    val songRes = storage.uploadPostSongAudio(
                        uid = currentUserId,
                        noteId = targetNoteId,
                        audioUri = songAudioUri,
                        audioMime = songAudioMime
                    )
                    if (songRes.isSuccess) {
                        val (url, path) = songRes.getOrThrow()
                        finalSongUrl = url
                        finalSongPath = path
                    } else {
                        _toastMessage.tryEmit(
                            songRes.exceptionOrNull()?.message ?: "Audio upload skipped — song title still saved."
                        )
                    }
                }
            }

            val finalMedia = (keptExistingMedia.map { it.toCloud() } + newlyUploaded).take(MAX_MEDIA_PER_NOTE)
            val result = repository.saveNote(
                editingNoteId = editingNoteId,
                targetNoteId = targetNoteId,
                authorProfile = me,
                title = title,
                content = content,
                category = category,
                paperStyle = paperStyle,
                visibility = visibility,
                friendUids = friendUids,
                mediaItems = finalMedia,
                songTitle = songTitle,
                songArtist = songArtist,
                songUrl = finalSongUrl,
                songStoragePath = finalSongPath,
                isReel = isReel
            )
            result.onSuccess {
                _toastMessage.tryEmit(
                    when {
                        editingNoteId != null -> "Post updated!"
                        isReel -> "Reel shared!"
                        else -> "Post shared online!"
                    }
                )
                popRoute()
            }.onFailure {
                if (newlyUploaded.isNotEmpty()) {
                    mediaStorage?.deleteMediaItems(newlyUploaded)
                }
            }
            onResult(result)
        }
    }

    fun recordNoteView(noteId: String) {
        if (noteId.isBlank() || !viewedNoteIds.add(noteId)) return
        viewModelScope.launch {
            repository.incrementViewCount(noteId)
        }
    }

    fun shareNoteToFriend(targetUid: String, targetName: String, note: NoteEntity) {
        val label = if (note.isReel) "Reel" else "Post"
        val headline = note.title.ifBlank { note.content.take(70) }
        val songSuffix = if (note.songTitle.isNotBlank()) "\n♪ ${note.songTitle}" else ""
        val shareBody = "Shared a $label from @${note.authorHandle}:\n\"$headline\"$songSuffix\nhttps://socialworld.app/post/${note.id}"
        viewModelScope.launch {
            repository.sendMessage(targetUid, shareBody)
                .onSuccess { _toastMessage.tryEmit("Shared with $targetName!") }
                .onFailure { _toastMessage.tryEmit("Could not share post") }
        }
    }

    fun deleteNote(noteId: String, popAfter: Boolean = false) {
        val attachedMedia = uiState.value.mediaByNoteId[noteId].orEmpty().map { it.toCloud() }
        viewModelScope.launch {
            repository.deleteNote(noteId)
                .onSuccess {
                    if (attachedMedia.isNotEmpty()) {
                        mediaStorage?.deleteMediaItems(attachedMedia)
                    }
                    _toastMessage.tryEmit("Note deleted")
                    if (popAfter) popRoute()
                }
                .onFailure {
                    _toastMessage.tryEmit(it.localizedMessage ?: "Failed to delete note")
                }
        }
    }

    fun toggleLike(note: NoteEntity) {
        viewModelScope.launch {
            repository.toggleLike(note.id)
                .onSuccess { liked ->
                    _likedNoteIds.update { if (liked) it + note.id else it - note.id }
                }
                .onFailure {
                    _toastMessage.tryEmit("Could not update like")
                }
        }
    }

    fun toggleBookmark(note: NoteEntity) {
        viewModelScope.launch {
            repository.toggleBookmark(note.id, note.isBookmarked)
                .onSuccess {
                    _toastMessage.tryEmit(
                        if (!note.isBookmarked) "Saved to bookmarks" else "Removed from bookmarks"
                    )
                }
                .onFailure {
                    _toastMessage.tryEmit("Could not update bookmark")
                }
        }
    }

    fun addComment(noteId: String, body: String, onSuccess: () -> Unit) {
        val me = uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.addComment(noteId, me, body)
                .onSuccess { onSuccess() }
                .onFailure { _toastMessage.tryEmit("Could not post comment") }
        }
    }

    fun sendFriendRequest(user: UserProfileEntity) {
        viewModelScope.launch {
            repository.sendFriendRequest(user.uid)
                .onSuccess { _toastMessage.tryEmit("Friend request sent to ${user.displayName}") }
                .onFailure { _toastMessage.tryEmit("Could not send request") }
        }
    }

    fun acceptFriendRequest(user: UserProfileEntity) {
        viewModelScope.launch {
            repository.acceptFriendRequest(user.uid)
                .onSuccess { _toastMessage.tryEmit("You and ${user.displayName} are now friends!") }
                .onFailure { _toastMessage.tryEmit("Could not accept request") }
        }
    }

    fun removeFriendship(user: UserProfileEntity, label: String = "Connection removed") {
        viewModelScope.launch {
            repository.removeFriendship(user.uid)
                .onSuccess { _toastMessage.tryEmit(label) }
                .onFailure { _toastMessage.tryEmit("Action failed") }
        }
    }

    fun sendMessage(recipientId: String, body: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.sendMessage(recipientId, body)
                .onSuccess { onSuccess() }
                .onFailure { _toastMessage.tryEmit("Could not send message") }
        }
    }

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    private companion object {
        const val TAG = "OnlineNoteCircleVM"
    }
}
