package com.example.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.GuestLocalMedia
import com.example.auth.GuestLocalPost
import com.example.auth.GuestLocalStory
import com.example.auth.GuestProfileData
import com.example.auth.GuestTrialManager
import com.example.auth.GuestTrialStatus
import com.example.auth.SecurityPreferences
import com.example.data.model.CommentEntity
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteEntity
import com.example.data.model.StoryGroupUi
import com.example.data.model.StoryUi
import com.example.data.model.UserProfileEntity
import com.example.ui.components.CreateContentSheet
import com.example.ui.components.FullscreenMediaViewer
import com.example.ui.components.ShareToFriendsDialog
import com.example.ui.components.copyPostLinkToClipboard
import com.example.ui.screens.ComposeNoteScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NoteDetailScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsViewerOverlay
import com.example.ui.screens.SearchDiscoverScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.theme.AppPreferences
import com.example.ui.viewmodel.MainTab
import com.example.util.MediaDownloadHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private sealed interface GuestSubScreen {
    data class Compose(val editingPostId: String? = null, val isReelMode: Boolean = false) : GuestSubScreen
    data class Detail(val postId: String) : GuestSubScreen
    data object CreateStory : GuestSubScreen
    data object Settings : GuestSubScreen
    data object Notifications : GuestSubScreen
}

@Composable
fun GuestFullAppShell(
    trialStatus: GuestTrialStatus,
    guestTrialManager: GuestTrialManager,
    appPreferences: AppPreferences,
    securityPreferences: SecurityPreferences,
    onRequestSignIn: () -> Unit,
    onTrialExpired: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    fun ensureNotExpired(): Boolean {
        val fresh = guestTrialManager.getStatus()
        if (fresh.isExpired) {
            onTrialExpired()
            return false
        }
        return true
    }

    var profileData by remember { mutableStateOf(guestTrialManager.getGuestProfile()) }
    var guestPosts by remember { mutableStateOf(guestTrialManager.getGuestPosts()) }
    var guestStories by remember { mutableStateOf(guestTrialManager.getGuestStories()) }
    var commentTick by remember { mutableIntStateOf(0) }

    var selectedTab by remember { mutableStateOf(MainTab.HOME) }
    var subScreen by remember { mutableStateOf<GuestSubScreen?>(null) }
    var selectedFilter by remember { mutableStateOf("For You") }
    var feedSearch by remember { mutableStateOf("") }
    var peopleSearch by remember { mutableStateOf("") }
    var activeVideoKey by remember { mutableStateOf<String?>(null) }
    var profileEditTrigger by remember { mutableIntStateOf(0) }

    var showCreateSheet by remember { mutableStateOf(false) }
    var fullscreenMedia by remember { mutableStateOf<Pair<List<MediaItemUi>, Int>?>(null) }
    var activeStoryGroup by remember { mutableStateOf<StoryGroupUi?>(null) }
    var shareTargetNote by remember { mutableStateOf<NoteEntity?>(null) }
    var reelsOverlayState by remember { mutableStateOf<Pair<List<NoteEntity>, Int>?>(null) }

    val showToast: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val currentUser = remember(profileData) {
        UserProfileEntity(
            uid = GUEST_UID,
            handle = profileData.handle,
            displayName = profileData.displayName,
            bio = profileData.bio,
            avatarColorHex = profileData.avatarColorHex,
            isCurrentUser = true,
            nickname = profileData.nickname,
            avatarUrl = profileData.avatarUri,
            city = profileData.city
        )
    }

    val allNotes = remember(guestPosts, profileData, commentTick) {
        guestPosts.map { post ->
            NoteEntity(
                id = post.id,
                authorId = GUEST_UID,
                authorName = profileData.displayName,
                authorHandle = profileData.handle,
                authorAvatarColor = profileData.avatarColorHex,
                title = post.title,
                content = post.content,
                category = post.category,
                paperStyle = post.paperStyle,
                visibility = post.visibility,
                imageUri = post.media.firstOrNull { !it.isVideo }?.url,
                likesCount = if (post.isLiked) 1 else 0,
                isLikedByMe = post.isLiked,
                commentsCount = guestTrialManager.getGuestComments(post.id).size,
                isBookmarked = post.isSaved,
                createdAt = post.createdAt,
                songTitle = post.songTitle,
                songArtist = post.songArtist,
                songUrl = post.songUrl,
                isReel = post.isReel,
                viewCount = post.viewCount
            )
        }
    }

    val mediaByNoteId = remember(guestPosts) {
        guestPosts.associate { post ->
            post.id to post.media.map { m ->
                MediaItemUi(
                    url = m.url,
                    type = if (m.isVideo) MediaType.VIDEO else MediaType.IMAGE,
                    storagePath = "",
                    mimeType = if (m.isVideo) "video/mp4" else "image/jpeg"
                )
            }
        }
    }

    val storyGroups = remember(guestStories, profileData) {
        if (guestStories.isEmpty()) emptyList()
        else listOf(
            StoryGroupUi(
                authorId = GUEST_UID,
                authorName = profileData.displayName,
                authorHandle = profileData.handle,
                authorAvatarColor = profileData.avatarColorHex,
                stories = guestStories.map { s ->
                    StoryUi(
                        id = s.id,
                        authorId = GUEST_UID,
                        authorName = profileData.displayName,
                        authorHandle = profileData.handle,
                        authorAvatarColor = profileData.avatarColorHex,
                        mediaUrl = s.mediaUrl,
                        mediaType = if (s.isVideo) MediaType.VIDEO else MediaType.IMAGE,
                        storagePath = "",
                        mimeType = if (s.isVideo) "video/mp4" else "image/jpeg",
                        caption = s.caption,
                        songTitle = s.songTitle,
                        songArtist = s.songArtist,
                        songUrl = s.songUrl,
                        songStoragePath = "",
                        createdAt = s.createdAt
                    )
                }
            )
        )
    }

    val trialLabel = when {
        trialStatus.remainingHours < 24 -> stringResource(
            R.string.guest_trial_hours_left,
            trialStatus.remainingHours.coerceAtLeast(1)
        )
        trialStatus.remainingDays == 1 -> stringResource(R.string.guest_trial_one_day_left)
        else -> stringResource(R.string.guest_trial_days_left, trialStatus.remainingDays)
    }

    val linkCopiedText = stringResource(R.string.link_copied)
    val copiedIdText = stringResource(R.string.profile_copied)

    val handleCopyLink: (NoteEntity) -> Unit = { note ->
        copyPostLinkToClipboard(context, note.id)
        showToast(linkCopiedText)
    }

    val handleDownload: (NoteEntity, MediaItemUi?) -> Unit = { note, explicitMedia ->
        if (ensureNotExpired()) {
            val targetMedia = explicitMedia ?: mediaByNoteId[note.id].orEmpty().firstOrNull()
            scope.launch {
                val res = MediaDownloadHelper.downloadPostWithBranding(context, note, targetMedia)
                res.onSuccess { showToast(it) }
                    .onFailure { showToast(it.message ?: "Download failed.") }
            }
        }
    }

    val toggleLike: (NoteEntity) -> Unit = { note ->
        if (ensureNotExpired()) {
            val updated = guestPosts.map { p ->
                if (p.id == note.id) p.copy(isLiked = !p.isLiked) else p
            }
            guestPosts = updated
            guestTrialManager.saveGuestPosts(updated)
        }
    }

    val toggleBookmark: (NoteEntity) -> Unit = { note ->
        if (ensureNotExpired()) {
            val updated = guestPosts.map { p ->
                if (p.id == note.id) p.copy(isSaved = !p.isSaved) else p
            }
            guestPosts = updated
            guestTrialManager.saveGuestPosts(updated)
            showToast(if (!note.isBookmarked) "Saved to Profile" else "Removed from Saved")
        }
    }

    val incrementView: (String) -> Unit = { postId ->
        val updated = guestPosts.map { p ->
            if (p.id == postId) p.copy(viewCount = p.viewCount + 1) else p
        }
        guestPosts = updated
        guestTrialManager.saveGuestPosts(updated)
    }

    val handleSelectTab: (MainTab) -> Unit = { tab ->
        if (ensureNotExpired()) {
            if (tab == MainTab.CREATE) {
                activeVideoKey = null
                showCreateSheet = true
            } else {
                selectedTab = tab
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        when (val screen = subScreen) {
            is GuestSubScreen.Compose -> {
                val editingNote = screen.editingPostId?.let { id -> allNotes.firstOrNull { it.id == id } }
                val existingMedia = screen.editingPostId?.let { id -> mediaByNoteId[id] }.orEmpty()
                ComposeNoteScreen(
                    existingNote = editingNote,
                    existingMedia = existingMedia,
                    initialReelMode = screen.isReelMode,
                    uploadProgress = null,
                    onBack = { subScreen = null },
                    onSave = { title, content, category, paperStyle, visibility, keptMedia, pendingMedia, songTitle, songArtist, songAudioUri, songAudioMime, songAudioUrl, isReel, onError ->
                        if (!ensureNotExpired()) return@ComposeNoteScreen
                        scope.launch {
                            runCatching {
                                val newMedia = pendingMedia.map { pm ->
                                    val savedPath = copyUriToGuestStorage(context, pm.uri, if (pm.type == MediaType.VIDEO) "mp4" else "jpg")
                                    GuestLocalMedia(
                                        id = pm.id,
                                        url = savedPath,
                                        isVideo = pm.type == MediaType.VIDEO
                                    )
                                }
                                val keptLocal = keptMedia.map { km ->
                                    GuestLocalMedia(
                                        id = UUID.randomUUID().toString(),
                                        url = km.url,
                                        isVideo = km.type == MediaType.VIDEO
                                    )
                                }
                                val resolvedSongUrl = when {
                                    songAudioUri != null -> {
                                        val ext = if (songAudioMime?.contains("m4a") == true) "m4a" else "mp3"
                                        copyUriToGuestStorage(context, songAudioUri, ext)
                                    }
                                    songAudioUrl.isNotBlank() -> songAudioUrl.trim()
                                    else -> editingNote?.songUrl.orEmpty()
                                }
                                val postId = screen.editingPostId ?: UUID.randomUUID().toString()
                                val existingPost = guestPosts.firstOrNull { it.id == postId }
                                val savedPost = GuestLocalPost(
                                    id = postId,
                                    title = title.trim(),
                                    content = content.trim(),
                                    category = category,
                                    paperStyle = paperStyle,
                                    visibility = visibility,
                                    createdAt = existingPost?.createdAt ?: System.currentTimeMillis(),
                                    isLiked = existingPost?.isLiked ?: false,
                                    isSaved = existingPost?.isSaved ?: false,
                                    viewCount = existingPost?.viewCount ?: 1,
                                    isReel = isReel || (keptLocal + newMedia).any { it.isVideo },
                                    songTitle = songTitle.trim(),
                                    songArtist = songArtist.trim(),
                                    songUrl = resolvedSongUrl,
                                    media = keptLocal + newMedia
                                )
                                val updated = listOf(savedPost) + guestPosts.filterNot { it.id == postId }
                                guestPosts = updated
                                guestTrialManager.saveGuestPosts(updated)
                                subScreen = null
                                showToast(if (screen.editingPostId != null) "Post updated!" else "Post shared locally!")
                            }.onFailure { err ->
                                onError(err.message ?: "Could not save post.")
                            }
                        }
                    }
                )
            }

            is GuestSubScreen.Detail -> {
                val note = allNotes.firstOrNull { it.id == screen.postId }
                val comments = remember(screen.postId, commentTick) {
                    guestTrialManager.getGuestComments(screen.postId).map { c ->
                        CommentEntity(
                            id = c.id,
                            noteId = screen.postId,
                            authorId = GUEST_UID,
                            authorName = c.authorName,
                            authorHandle = c.authorHandle,
                            authorAvatarColor = profileData.avatarColorHex,
                            body = c.body,
                            createdAt = c.createdAt
                        )
                    }
                }
                NoteDetailScreen(
                    note = note,
                    comments = comments,
                    currentUserId = GUEST_UID,
                    onBack = { subScreen = null },
                    onAuthorClick = {
                        subScreen = null
                        selectedTab = MainTab.PROFILE
                    },
                    onLikeClick = toggleLike,
                    onBookmarkClick = toggleBookmark,
                    onEditClick = { subScreen = GuestSubScreen.Compose(editingPostId = it.id, isReelMode = it.isReel) },
                    onDeleteConfirm = { postId ->
                        val updated = guestPosts.filterNot { it.id == postId }
                        guestPosts = updated
                        guestTrialManager.saveGuestPosts(updated)
                        subScreen = null
                        showToast("Post deleted.")
                    },
                    onSendComment = { body, onDone ->
                        if (ensureNotExpired()) {
                            guestTrialManager.addGuestComment(screen.postId, profileData.displayName, profileData.handle, body)
                            commentTick += 1
                            onDone()
                        }
                    },
                    mediaItems = mediaByNoteId[screen.postId].orEmpty(),
                    activeVideoKey = activeVideoKey,
                    onVideoActivated = { activeVideoKey = it },
                    onMediaClick = { items, index ->
                        activeVideoKey = null
                        fullscreenMedia = items to index
                    }
                )
            }

            GuestSubScreen.CreateStory -> {
                CreateStoryScreen(
                    uploadProgress = null,
                    onBack = { subScreen = null },
                    onPublish = { mediaUri, mediaType, _, caption, songTitle, songArtist, audioUri, audioMime, onError ->
                        if (!ensureNotExpired()) return@CreateStoryScreen
                        scope.launch {
                            runCatching {
                                val mediaPath = copyUriToGuestStorage(context, mediaUri, if (mediaType == MediaType.VIDEO) "mp4" else "jpg")
                                val audioPath = audioUri?.let {
                                    val ext = if (audioMime?.contains("m4a") == true) "m4a" else "mp3"
                                    copyUriToGuestStorage(context, it, ext)
                                }.orEmpty()
                                val now = System.currentTimeMillis()
                                val story = GuestLocalStory(
                                    id = UUID.randomUUID().toString(),
                                    mediaUrl = mediaPath,
                                    isVideo = mediaType == MediaType.VIDEO,
                                    caption = caption.trim(),
                                    songTitle = songTitle.trim(),
                                    songArtist = songArtist.trim(),
                                    songUrl = audioPath,
                                    createdAt = now,
                                    expiresAt = now + 24 * 60 * 60 * 1000L
                                )
                                val updated = listOf(story) + guestStories
                                guestStories = updated
                                guestTrialManager.saveGuestStories(updated)
                                subScreen = null
                                showToast("Story added for 24 hours!")
                            }.onFailure { err ->
                                onError(err.message ?: "Could not add story.")
                            }
                        }
                    }
                )
            }

            GuestSubScreen.Settings -> {
                SettingsScreen(
                    userId = GUEST_UID,
                    securityPreferences = securityPreferences,
                    onBack = { subScreen = null },
                    onOpenEditProfile = {
                        subScreen = null
                        selectedTab = MainTab.PROFILE
                        profileEditTrigger += 1
                    },
                    onSignOut = onRequestSignIn,
                    onToast = showToast,
                    appPreferences = appPreferences,
                    isGuestMode = true,
                    guestTrialDaysLeft = trialStatus.remainingDays,
                    onOpenLogin = onRequestSignIn
                )
            }

            GuestSubScreen.Notifications -> {
                NotificationsScreen(
                    notifications = emptyList(),
                    followingIds = emptySet(),
                    onBack = { subScreen = null },
                    onNotificationClick = {},
                    onMarkAllRead = {},
                    onDeleteNotification = {},
                    onToggleFollowFromNotification = {},
                    isGuestMode = true,
                    onRequestSignIn = onRequestSignIn
                )
            }

            null -> {
                BackHandler(enabled = selectedTab != MainTab.HOME) {
                    selectedTab = MainTab.HOME
                }
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val useRail = maxWidth >= 600.dp

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets.safeDrawing,
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        bottomBar = {
                            if (!useRail) {
                                NoteCircleBottomBar(
                                    selectedTab = selectedTab,
                                    pendingRequests = 0,
                                    unreadMessages = 0,
                                    onSelectTab = handleSelectTab
                                )
                            }
                        }
                    ) { innerPadding ->
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (useRail) {
                                NoteCircleNavRail(
                                    selectedTab = selectedTab,
                                    pendingRequests = 0,
                                    unreadMessages = 0,
                                    onSelectTab = handleSelectTab
                                )
                            }

                            Crossfade(
                                targetState = selectedTab,
                                modifier = Modifier.weight(1f),
                                label = "guest_tab_crossfade"
                            ) { tab ->
                                when (tab) {
                                    MainTab.HOME -> FeedScreen(
                                        currentUser = currentUser,
                                        notes = allNotes,
                                        friendships = emptyMap(),
                                        selectedFilter = selectedFilter,
                                        searchQuery = feedSearch,
                                        onFilterChange = { selectedFilter = it },
                                        onSearchQueryChange = { feedSearch = it },
                                        onOpenCompose = { subScreen = GuestSubScreen.Compose() },
                                        onNoteClick = {
                                            incrementView(it.id)
                                            subScreen = GuestSubScreen.Detail(it.id)
                                        },
                                        onAuthorClick = { selectedTab = MainTab.PROFILE },
                                        onLikeClick = toggleLike,
                                        onBookmarkClick = toggleBookmark,
                                        mediaByNoteId = mediaByNoteId,
                                        activeVideoKey = activeVideoKey,
                                        onVideoActivated = { activeVideoKey = it },
                                        onMediaClick = { items, index ->
                                            activeVideoKey = null
                                            fullscreenMedia = items to index
                                        },
                                        storyGroups = storyGroups,
                                        followingIds = emptySet(),
                                        onCreateStory = { subScreen = GuestSubScreen.CreateStory },
                                        onOpenStoryGroup = { activeStoryGroup = it },
                                        onSeeAllPeopleClick = { selectedTab = MainTab.SEARCH },
                                        onShareClick = { shareTargetNote = it },
                                        onCopyLinkClick = handleCopyLink,
                                        onDownloadClick = { note -> handleDownload(note, null) },
                                        onOpenReels = { reels, idx -> reelsOverlayState = reels to idx },
                                        onCreateReel = { subScreen = GuestSubScreen.Compose(isReelMode = true) },
                                        unreadNotificationsCount = 0,
                                        onOpenNotifications = { subScreen = GuestSubScreen.Notifications }
                                    )

                                    MainTab.SEARCH -> SearchDiscoverScreen(
                                        currentUser = currentUser,
                                        allUsers = emptyList(),
                                        friendships = emptyMap(),
                                        searchQuery = peopleSearch,
                                        onSearchQueryChange = { peopleSearch = it },
                                        dismissedSuggestionIds = emptySet(),
                                        onDismissSuggestion = {},
                                        onUserClick = { selectedTab = MainTab.PROFILE },
                                        onAcceptRequest = {},
                                        onDeclineRequest = {},
                                        onAddFriend = {},
                                        onCancelRequest = {},
                                        onMessageClick = { onRequestSignIn() },
                                        allNotes = allNotes,
                                        mediaByNoteId = mediaByNoteId,
                                        activeVideoKey = activeVideoKey,
                                        onVideoActivated = { activeVideoKey = it },
                                        onMediaClick = { items, index ->
                                            activeVideoKey = null
                                            fullscreenMedia = items to index
                                        },
                                        onNoteClick = {
                                            incrementView(it.id)
                                            subScreen = GuestSubScreen.Detail(it.id)
                                        },
                                        onLikeClick = toggleLike,
                                        onBookmarkClick = toggleBookmark,
                                        onShareClick = { shareTargetNote = it },
                                        onCopyLinkClick = handleCopyLink,
                                        communities = emptyList(),
                                        onCommunityClick = { onRequestSignIn() },
                                        onCreateCommunity = { _, _, _, _, onError, _ ->
                                            onError("Sign in with Google or Phone to create online groups.")
                                        }
                                    )

                                    MainTab.CREATE -> Unit

                                    MainTab.INBOX -> MessagesScreen(
                                        currentUser = currentUser,
                                        allUsers = emptyList(),
                                        friendships = emptyMap(),
                                        conversations = emptyList(),
                                        onOpenChat = { onRequestSignIn() },
                                        onOpenNotifications = { subScreen = GuestSubScreen.Notifications }
                                    )

                                    MainTab.PROFILE -> ProfileScreen(
                                        currentUser = currentUser,
                                        allNotes = allNotes,
                                        friendsCount = 0,
                                        onNoteClick = {
                                            incrementView(it.id)
                                            subScreen = GuestSubScreen.Detail(it.id)
                                        },
                                        onAuthorClick = {},
                                        onLikeClick = toggleLike,
                                        onBookmarkClick = toggleBookmark,
                                        onCopiedToast = { showToast(copiedIdText) },
                                        onSignOut = onRequestSignIn,
                                        onSaveProfile = { name, handle, bio, color, nickname, city, avatarUri, onError, onSuccess ->
                                            if (name.trim().isEmpty()) {
                                                onError("Please enter your name")
                                                return@ProfileScreen
                                            }
                                            if (handle.trim().length < 3) {
                                                onError("Username must be at least 3 characters")
                                                return@ProfileScreen
                                            }
                                            scope.launch {
                                                val savedAvatar = avatarUri?.let {
                                                    runCatching { copyUriToGuestStorage(context, it, "jpg") }.getOrNull()
                                                } ?: profileData.avatarUri
                                                val updated = GuestProfileData(
                                                    displayName = name.trim(),
                                                    nickname = nickname.trim(),
                                                    handle = handle.trim(),
                                                    bio = bio.trim(),
                                                    city = city.trim(),
                                                    avatarColorHex = color,
                                                    avatarUri = savedAvatar
                                                )
                                                profileData = updated
                                                guestTrialManager.saveGuestProfile(updated)
                                                onSuccess()
                                                showToast("Guest profile updated!")
                                            }
                                        },
                                        mediaByNoteId = mediaByNoteId,
                                        activeVideoKey = activeVideoKey,
                                        onVideoActivated = { activeVideoKey = it },
                                        onMediaClick = { items, index ->
                                            activeVideoKey = null
                                            fullscreenMedia = items to index
                                        },
                                        onOpenSettings = { subScreen = GuestSubScreen.Settings },
                                        openEditTrigger = profileEditTrigger,
                                        onShareClick = { shareTargetNote = it },
                                        onCopyLinkClick = handleCopyLink,
                                        onDownloadClick = { note -> handleDownload(note, null) },
                                        isGuestMode = true,
                                        guestTrialStatusText = trialLabel,
                                        onSignInFromGuest = onRequestSignIn
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (subScreen != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 16.dp)
            ) {
                SnackbarHost(snackbarHostState)
            }
        }

        fullscreenMedia?.let { viewer ->
            FullscreenMediaViewer(
                mediaItems = viewer.first,
                initialIndex = viewer.second,
                onDismiss = { fullscreenMedia = null }
            )
        }

        activeStoryGroup?.let { group ->
            StoryViewerOverlay(
                storyGroup = group,
                currentUserId = GUEST_UID,
                onDismiss = { activeStoryGroup = null },
                onDeleteStory = { deleted ->
                    val updated = guestStories.filterNot { it.id == deleted.id }
                    guestStories = updated
                    guestTrialManager.saveGuestStories(updated)
                    if (updated.isEmpty()) activeStoryGroup = null
                },
                onAuthorClick = { selectedTab = MainTab.PROFILE }
            )
        }

        reelsOverlayState?.let { state ->
            val latest = remember(state.first, allNotes) {
                val byId = allNotes.associateBy { it.id }
                state.first.map { old -> byId[old.id] ?: old }
            }
            ReelsViewerOverlay(
                reels = latest,
                mediaByNoteId = mediaByNoteId,
                initialIndex = state.second,
                onDismiss = { reelsOverlayState = null },
                onReelViewed = incrementView,
                onLikeClick = toggleLike,
                onCommentClick = { reel ->
                    reelsOverlayState = null
                    subScreen = GuestSubScreen.Detail(reel.id)
                },
                onShareClick = { shareTargetNote = it },
                onCopyLinkClick = handleCopyLink,
                onBookmarkClick = toggleBookmark,
                onDownloadClick = { reel, media -> handleDownload(reel, media) },
                onAuthorClick = {
                    reelsOverlayState = null
                    selectedTab = MainTab.PROFILE
                }
            )
        }

        if (showCreateSheet) {
            CreateContentSheet(
                onDismiss = { showCreateSheet = false },
                onCreateStory = { subScreen = GuestSubScreen.CreateStory },
                onCreatePhotoPost = { subScreen = GuestSubScreen.Compose(isReelMode = false) },
                onCreateReel = { subScreen = GuestSubScreen.Compose(isReelMode = true) }
            )
        }

        shareTargetNote?.let { target ->
            ShareToFriendsDialog(
                note = target,
                recipients = emptyList(),
                onShareToUser = {},
                onCopyLink = { handleCopyLink(target) },
                onDismiss = { shareTargetNote = null }
            )
        }
    }
}

private suspend fun copyUriToGuestStorage(context: Context, uri: Uri, extension: String): String =
    withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "guest_media").apply { mkdirs() }
        val target = File(dir, "${UUID.randomUUID()}.$extension")
        val input = context.contentResolver.openInputStream(uri)
            ?: error("Could not read selected file.")
        input.use { src ->
            target.outputStream().use { dst ->
                src.copyTo(dst)
            }
        }
        Uri.fromFile(target).toString()
    }

private const val GUEST_UID = "local_guest_user"
