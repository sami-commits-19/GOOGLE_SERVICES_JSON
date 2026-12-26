package com.example.ui.viewmodel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.CloudFollow
import com.example.data.model.CommunityPostUi
import com.example.data.model.CommunityUi
import com.example.data.model.MediaType
import com.example.data.model.ProfileViewUi
import com.example.data.model.StoryGroupUi
import com.example.data.model.StoryUi
import com.example.data.model.UserProfileEntity
import com.example.data.repository.MediaStorageRepository
import com.example.data.repository.SocialFeaturesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SocialUiState(
    val follows: List<CloudFollow> = emptyList(),
    val myFollowerIds: Set<String> = emptySet(),
    val myFollowingIds: Set<String> = emptySet(),
    val followersCountByUser: Map<String, Int> = emptyMap(),
    val followingCountByUser: Map<String, Int> = emptyMap(),
    val profileViews: List<ProfileViewUi> = emptyList(),
    val storyGroups: List<StoryGroupUi> = emptyList(),
    val communities: List<CommunityUi> = emptyList()
)

class SocialFeaturesViewModel(
    private val repository: SocialFeaturesRepository,
    private val mediaStorage: MediaStorageRepository,
    val currentUserId: String,
    private val onToast: (String) -> Unit
) : ViewModel() {

    private val _storyUploadProgress = MutableStateFlow<Float?>(null)
    val storyUploadProgress: StateFlow<Float?> = _storyUploadProgress.asStateFlow()

    val socialState: StateFlow<SocialUiState> = combine(
        repository.observeAllFollows(currentUserId).catch { emit(emptyList()) },
        repository.observeMyProfileViews(currentUserId).catch { emit(emptyList()) },
        repository.observeActiveStories(currentUserId).catch { emit(emptyList()) },
        repository.observeCommunities(currentUserId).catch { emit(emptyList()) }
    ) { follows, views, stories, communities ->
        val myFollowers = follows.filter { it.targetUid == currentUserId }.map { it.followerUid }.toSet()
        val myFollowing = follows.filter { it.followerUid == currentUserId }.map { it.targetUid }.toSet()
        val followersMap = follows.groupingBy { it.targetUid }.eachCount()
        val followingMap = follows.groupingBy { it.followerUid }.eachCount()

        val groups = stories
            .groupBy { it.authorId }
            .map { (authorId, authorStories) ->
                val head = authorStories.first()
                StoryGroupUi(
                    authorId = authorId,
                    authorName = head.authorName,
                    authorHandle = head.authorHandle,
                    authorAvatarColor = head.authorAvatarColor,
                    stories = authorStories.sortedBy { it.createdAt }
                )
            }
            .sortedByDescending { group ->
                if (group.authorId == currentUserId) Long.MAX_VALUE
                else group.stories.maxOfOrNull { it.createdAt } ?: 0L
            }

        SocialUiState(
            follows = follows,
            myFollowerIds = myFollowers,
            myFollowingIds = myFollowing,
            followersCountByUser = followersMap,
            followingCountByUser = followingMap,
            profileViews = views,
            storyGroups = groups,
            communities = communities
        )
    }.catch { error ->
        Log.w(TAG, "Social state error", error.unwrapFirestoreError())
        emit(SocialUiState())
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SocialUiState()
    )

    fun isFollowing(targetUid: String): Boolean =
        targetUid in socialState.value.myFollowingIds

    fun followersOf(uid: String): Set<String> =
        socialState.value.follows.filter { it.targetUid == uid }.map { it.followerUid }.toSet()

    fun followingOf(uid: String): Set<String> =
        socialState.value.follows.filter { it.followerUid == uid }.map { it.targetUid }.toSet()

    fun toggleFollow(targetUser: UserProfileEntity) {
        val currentlyFollowing = isFollowing(targetUser.uid)
        viewModelScope.launch {
            val res = if (currentlyFollowing) {
                repository.unfollowUser(targetUser.uid)
            } else {
                repository.followUser(targetUser.uid)
            }
            res.onSuccess {
                onToast(
                    if (currentlyFollowing) "Unfollowed ${targetUser.displayName}"
                    else "Following ${targetUser.displayName}"
                )
            }.onFailure {
                onToast(it.localizedMessage ?: "Could not update follow status")
            }
        }
    }

    fun recordProfileView(targetUid: String, viewer: UserProfileEntity) {
        if (targetUid == viewer.uid) return
        viewModelScope.launch {
            repository.recordProfileView(targetUid, viewer)
        }
    }

    fun publishStory(
        author: UserProfileEntity,
        mediaUri: Uri,
        mediaType: MediaType,
        mediaMime: String,
        caption: String,
        songTitle: String,
        songArtist: String,
        audioUri: Uri?,
        audioMime: String?,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val storyId = repository.generateStoryId()
            _storyUploadProgress.value = 0f
            val uploadRes = mediaStorage.uploadStoryAssets(
                uid = currentUserId,
                storyId = storyId,
                mediaUri = mediaUri,
                mediaType = mediaType,
                mediaMime = mediaMime,
                audioUri = audioUri,
                audioMime = audioMime,
                onProgress = { _storyUploadProgress.value = it }
            )
            _storyUploadProgress.value = null
            val uploaded = uploadRes.getOrElse { err ->
                onError(err.message ?: "Story upload failed")
                return@launch
            }

            val saveRes = repository.createStory(
                storyId = storyId,
                author = author,
                mediaUrl = uploaded.mediaUrl,
                mediaType = mediaType,
                storagePath = uploaded.mediaStoragePath,
                mimeType = uploaded.mediaMimeType,
                caption = caption,
                songTitle = songTitle,
                songArtist = songArtist,
                songUrl = uploaded.songUrl,
                songStoragePath = uploaded.songStoragePath
            )
            saveRes.onSuccess {
                onToast("Story shared for 24 hours!")
                onSuccess()
            }.onFailure { err ->
                mediaStorage.deleteStoragePath(uploaded.mediaStoragePath)
                mediaStorage.deleteStoragePath(uploaded.songStoragePath)
                onError(err.message ?: "Could not publish story")
            }
        }
    }

    fun deleteStory(story: StoryUi) {
        viewModelScope.launch {
            repository.deleteStory(story.id)
                .onSuccess {
                    mediaStorage.deleteStoragePath(story.storagePath)
                    mediaStorage.deleteStoragePath(story.songStoragePath)
                    onToast("Story deleted")
                }
                .onFailure { onToast("Could not delete story") }
        }
    }

    fun createCommunity(
        creator: UserProfileEntity,
        name: String,
        description: String,
        category: String,
        coverColorHex: String,
        onError: (String) -> Unit,
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            repository.createCommunity(creator, name, description, category, coverColorHex)
                .onSuccess { cid ->
                    onToast("Community created!")
                    onSuccess(cid)
                }
                .onFailure { err ->
                    onError(err.message ?: "Could not create community")
                }
        }
    }

    fun observeCommunityMemberIds(communityId: String): Flow<Set<String>> =
        repository.observeCommunityMemberIds(currentUserId, communityId)
            .catch { emit(emptySet()) }

    fun observeCommunityPosts(communityId: String): Flow<List<CommunityPostUi>> =
        repository.observeCommunityPosts(currentUserId, communityId)
            .catch { emit(emptyList()) }

    fun toggleJoinCommunity(communityId: String, currentlyMember: Boolean) {
        viewModelScope.launch {
            repository.toggleJoinCommunity(communityId, currentlyMember)
                .onSuccess { joined ->
                    onToast(if (joined) "Joined community!" else "Left community")
                }
                .onFailure { onToast("Action failed") }
        }
    }

    fun addCommunityPost(
        communityId: String,
        author: UserProfileEntity,
        title: String,
        content: String,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.addCommunityPost(communityId, author, title, content)
                .onSuccess { onSuccess() }
                .onFailure { onToast("Could not share post") }
        }
    }

    fun deleteCommunityPost(communityId: String, postId: String) {
        viewModelScope.launch {
            repository.deleteCommunityPost(communityId, postId)
                .onSuccess { onToast("Post removed") }
                .onFailure { onToast("Could not remove post") }
        }
    }

    private companion object {
        const val TAG = "SocialFeaturesVM"
    }
}
