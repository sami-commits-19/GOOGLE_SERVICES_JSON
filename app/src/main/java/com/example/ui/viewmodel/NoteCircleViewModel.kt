package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.model.CommentEntity
import com.example.data.model.ConversationPreview
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.NoteVisibility
import com.example.data.model.UserProfileEntity
import com.example.data.repository.NoteCircleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val route: String) {
    HOME("home"),
    SEARCH("search"),
    CREATE("create"),
    INBOX("inbox"),
    PROFILE("profile")
}

sealed class ScreenRoute {
    data class NoteDetail(val noteId: String) : ScreenRoute()
    data class ComposeNote(val editingNoteId: String? = null, val isReelMode: Boolean = false) : ScreenRoute()
    data class UserProfile(val userId: String) : ScreenRoute()
    data class ChatThread(val otherUserId: String) : ScreenRoute()
    data object CreateStory : ScreenRoute()
    data class CommunityDetail(val communityId: String) : ScreenRoute()
    data object Notifications : ScreenRoute()
    data object Settings : ScreenRoute()
}

data class HomeUiState(
    val isReady: Boolean = false,
    val currentUser: UserProfileEntity? = null,
    val allUsers: List<UserProfileEntity> = emptyList(),
    val allNotes: List<NoteEntity> = emptyList(),
    val friendships: Map<String, FriendshipEntity> = emptyMap(),
    val conversations: List<ConversationPreview> = emptyList(),
    val unreadMessagesTotal: Int = 0,
    val pendingRequestsCount: Int = 0
)

class NoteCircleViewModel(
    private val repository: NoteCircleRepository
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    val selectedTab: StateFlow<MainTab> = _selectedTab.asStateFlow()

    private val _backStack = MutableStateFlow<List<ScreenRoute>>(emptyList())
    val backStack: StateFlow<List<ScreenRoute>> = _backStack.asStateFlow()

    private val _selectedFilter = MutableStateFlow("All")
    val selectedFilter: StateFlow<String> = _selectedFilter.asStateFlow()

    private val _feedSearchQuery = MutableStateFlow("")
    val feedSearchQuery: StateFlow<String> = _feedSearchQuery.asStateFlow()

    private val _peopleSearchQuery = MutableStateFlow("")
    val peopleSearchQuery: StateFlow<String> = _peopleSearchQuery.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.currentUser,
        repository.allUsers,
        repository.allNotes,
        repository.allFriendships,
        repository.conversations
    ) { me, users, notes, friendships, conversations ->
        val friendshipMap = friendships.associateBy { it.otherUserId }
        val friendIds = friendships
            .filter { it.status == FriendshipStatus.FRIEND.name }
            .map { it.otherUserId }
            .toSet()

        val visibleNotes = if (me == null) {
            emptyList()
        } else {
            notes.filter { note ->
                note.visibility == NoteVisibility.PUBLIC.name ||
                    note.authorId == me.uid ||
                    note.authorId in friendIds
            }
        }

        val pendingCount = friendships.count {
            it.status == FriendshipStatus.REQUEST_RECEIVED.name
        }
        val unreadTotal = conversations.sumOf { it.unreadCount }

        HomeUiState(
            isReady = true,
            currentUser = me,
            allUsers = users,
            allNotes = visibleNotes,
            friendships = friendshipMap,
            conversations = conversations,
            unreadMessagesTotal = unreadTotal,
            pendingRequestsCount = pendingCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = HomeUiState(isReady = false)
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

    fun observeNote(noteId: String): Flow<NoteEntity?> = repository.observeNote(noteId)

    fun observeComments(noteId: String): Flow<List<CommentEntity>> =
        repository.observeComments(noteId)

    fun observeUser(uid: String): Flow<UserProfileEntity?> = repository.observeUser(uid)

    fun observeConversation(currentUid: String, otherUid: String): Flow<List<MessageEntity>> =
        repository.observeConversation(currentUid, otherUid)

    fun saveProfile(
        displayName: String,
        handle: String,
        bio: String,
        avatarColorHex: String,
        onResult: (Result<UserProfileEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.createOrUpdateCurrentUser(
                displayName = displayName,
                rawHandle = handle,
                bio = bio,
                avatarColorHex = avatarColorHex
            )
            result.onSuccess {
                _toastMessage.tryEmit("Profile saved as @${it.handle}")
            }
            onResult(result)
        }
    }

    fun saveNote(
        editingNoteId: String?,
        title: String,
        content: String,
        category: String,
        paperStyle: String,
        visibility: String,
        imageUri: String?,
        onResult: (Result<NoteEntity>) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.saveNote(
                editingNoteId = editingNoteId,
                title = title,
                content = content,
                category = category,
                paperStyle = paperStyle,
                visibility = visibility,
                imageUri = imageUri
            )
            result.onSuccess {
                val msg = if (editingNoteId == null) "Note shared!" else "Note updated!"
                _toastMessage.tryEmit(msg)
                popRoute()
            }
            onResult(result)
        }
    }

    fun deleteNote(noteId: String, popAfter: Boolean = false) {
        viewModelScope.launch {
            repository.deleteNote(noteId)
            _toastMessage.tryEmit("Note deleted")
            if (popAfter) popRoute()
        }
    }

    fun toggleLike(note: NoteEntity) {
        viewModelScope.launch {
            repository.toggleLike(note)
        }
    }

    fun toggleBookmark(note: NoteEntity) {
        viewModelScope.launch {
            repository.toggleBookmark(note)
            _toastMessage.tryEmit(
                if (!note.isBookmarked) "Saved to bookmarks" else "Removed from bookmarks"
            )
        }
    }

    fun addComment(noteId: String, body: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = repository.addComment(noteId, body)
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun sendFriendRequest(user: UserProfileEntity) {
        viewModelScope.launch {
            repository.sendFriendRequest(user.uid)
            _toastMessage.tryEmit("Friend request sent to ${user.displayName}")
        }
    }

    fun acceptFriendRequest(user: UserProfileEntity) {
        viewModelScope.launch {
            repository.acceptFriendRequest(user.uid)
            _toastMessage.tryEmit("You and ${user.displayName} are now friends!")
        }
    }

    fun removeFriendship(user: UserProfileEntity, label: String = "Connection removed") {
        viewModelScope.launch {
            repository.removeFriendship(user.uid)
            _toastMessage.tryEmit(label)
        }
    }

    fun sendMessage(recipientId: String, body: String, onSuccess: () -> Unit) {
        viewModelScope.launch {
            val result = repository.sendMessage(recipientId, body)
            if (result.isSuccess) {
                onSuccess()
            }
        }
    }

    fun markConversationRead(otherUserId: String) {
        viewModelScope.launch {
            repository.markConversationRead(otherUserId)
        }
    }

    fun emitToast(message: String) {
        _toastMessage.tryEmit(message)
    }

    class Factory(private val repository: NoteCircleRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return NoteCircleViewModel(repository) as T
        }
    }
}
