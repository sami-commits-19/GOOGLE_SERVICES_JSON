package com.example.ui

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.GuestTrialManager
import com.example.auth.SecurityPreferences
import com.example.auth.signOutFromGoogle
import com.example.data.model.AppNotificationUi
import com.example.data.model.CitySuggestions
import com.example.data.model.FriendshipStatus
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteEntity
import com.example.data.model.NotificationType
import com.example.data.model.StoryGroupUi
import com.example.data.model.UserProfileEntity
import com.example.data.repository.FirestoreNoteCircleRepository
import com.example.data.repository.MediaStorageRepository
import com.example.data.repository.SocialFeaturesRepository
import com.example.ui.components.CreateContentSheet
import com.example.ui.components.FullscreenMediaViewer
import com.example.ui.components.ShareToFriendsDialog
import com.example.ui.components.copyPostLinkToClipboard
import com.example.ui.screens.AnimatedIntroScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CommunityDetailScreen
import com.example.ui.screens.ComposeNoteScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NoteDetailScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ReelsViewerOverlay
import com.example.ui.screens.SearchDiscoverScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.screens.TwoStepVerifyScreen
import com.example.ui.screens.UserProfileScreen
import com.example.ui.theme.AppPreferences
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.OnlineNoteCircleViewModel
import com.example.ui.viewmodel.ScreenRoute
import com.example.ui.viewmodel.SocialFeaturesViewModel
import com.example.util.MediaDownloadHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

@Composable
fun NoteCircleRootApp(
    appPreferences: AppPreferences
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val guestTrialManager = remember(context) { GuestTrialManager(context) }

    var introFinished by remember { mutableStateOf(false) }
    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var guestTrialStatus by remember {
        mutableStateOf(
            if (firebaseUser == null) guestTrialManager.getOrStartTrial()
            else guestTrialManager.getStatus()
        )
    }
    var guestMode by remember {
        mutableStateOf(firebaseUser == null && !guestTrialStatus.isExpired)
    }

    // Enforce expiry immediately when returning from background
    DisposableEffect(lifecycleOwner, guestTrialManager) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && Firebase.auth.currentUser == null) {
                val updated = guestTrialManager.getStatus()
                guestTrialStatus = updated
                if (updated.isExpired) {
                    guestMode = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Enforce expiry while the app stays open across the 7-day mark
    LaunchedEffect(firebaseUser, guestTrialManager) {
        while (firebaseUser == null) {
            val updated = guestTrialManager.getStatus()
            guestTrialStatus = updated
            if (updated.isExpired) {
                guestMode = false
                break
            }
            delay(60_000L)
        }
    }

    DisposableEffect(guestTrialManager) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val current = auth.currentUser
            firebaseUser = current
            if (current != null) {
                guestMode = false
            } else {
                val updated = guestTrialManager.getStatus()
                guestTrialStatus = updated
                if (updated.isExpired) {
                    guestMode = false
                }
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    if (!introFinished) {
        AnimatedIntroScreen(onFinished = { introFinished = true })
        return
    }

    val user = firebaseUser
    if (user == null) {
        val effectiveStatus = guestTrialStatus
        if (guestMode && !effectiveStatus.isExpired) {
            val securityPreferences = remember(context) { SecurityPreferences(context) }
            GuestFullAppShell(
                trialStatus = effectiveStatus,
                guestTrialManager = guestTrialManager,
                appPreferences = appPreferences,
                securityPreferences = securityPreferences,
                onRequestSignIn = { guestMode = false },
                onTrialExpired = {
                    guestTrialStatus = guestTrialManager.getStatus()
                    guestMode = false
                }
            )
        } else {
            GoogleAuthScreen(
                guestTrialStatus = effectiveStatus,
                onAuthSuccess = {
                    guestMode = false
                    firebaseUser = Firebase.auth.currentUser
                },
                onContinueAsGuest = {
                    val refreshed = guestTrialManager.getOrStartTrial()
                    guestTrialStatus = refreshed
                    guestMode = !refreshed.isExpired
                }
            )
        }
    } else {
        key(user.uid) {
            val securityPreferences = remember(context) { SecurityPreferences(context) }
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            var twoStepUnlocked by remember(user.uid) {
                mutableStateOf(!securityPreferences.isTwoStepEnabled(user.uid))
            }

            if (!twoStepUnlocked && securityPreferences.isTwoStepEnabled(user.uid)) {
                TwoStepVerifyScreen(
                    onVerifyPin = { pin -> securityPreferences.verifyPin(user.uid, pin) },
                    onUnlocked = { twoStepUnlocked = true },
                    onSignOut = { signOutFromGoogle(credentialManager, scope) }
                )
            } else {
                val viewModel: OnlineNoteCircleViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            OnlineNoteCircleViewModel(
                                repository = FirestoreNoteCircleRepository(db),
                                currentUserId = user.uid,
                                mediaStorage = MediaStorageRepository(app)
                            )
                        }
                    }
                )
                val socialViewModel: SocialFeaturesViewModel = viewModel(
                    key = "social_${user.uid}",
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            SocialFeaturesViewModel(
                                repository = SocialFeaturesRepository(db),
                                mediaStorage = MediaStorageRepository(app),
                                currentUserId = user.uid,
                                onToast = { viewModel.emitToast(it) }
                            )
                        }
                    }
                )
                NoteCircleOnlineShell(
                    viewModel = viewModel,
                    socialViewModel = socialViewModel,
                    securityPreferences = securityPreferences,
                    appPreferences = appPreferences
                )
            }
        }
    }
}

@Composable
private fun NoteCircleOnlineShell(
    viewModel: OnlineNoteCircleViewModel,
    socialViewModel: SocialFeaturesViewModel,
    securityPreferences: SecurityPreferences,
    appPreferences: AppPreferences
) {
    var profileEditTrigger by remember { mutableStateOf(0) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val backStack by viewModel.backStack.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val feedSearch by viewModel.feedSearchQuery.collectAsStateWithLifecycle()
    val peopleSearch by viewModel.peopleSearchQuery.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val activeVideoKey by viewModel.activeVideoKey.collectAsStateWithLifecycle()
    val dismissedSuggestions by viewModel.dismissedSuggestionIds.collectAsStateWithLifecycle()
    val socialState by socialViewModel.socialState.collectAsStateWithLifecycle()
    val storyUploadProgress by socialViewModel.storyUploadProgress.collectAsStateWithLifecycle()

    var fullscreenMedia by remember { mutableStateOf<Pair<List<MediaItemUi>, Int>?>(null) }
    var activeStoryGroup by remember { mutableStateOf<StoryGroupUi?>(null) }
    var showCreateSheet by remember { mutableStateOf(false) }
    var shareTargetNote by remember { mutableStateOf<NoteEntity?>(null) }
    var reelsOverlayState by remember { mutableStateOf<Pair<List<NoteEntity>, Int>?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collectLatest { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!uiState.isReady) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        }
        return
    }

    if (uiState.errorMessage != null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = uiState.errorMessage!!,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { signOutFromGoogle(credentialManager, scope) }
                ) {
                    Text("Sign Out")
                }
            }
        }
        return
    }

    val currentUser = uiState.currentUser
    if (currentUser == null) {
        OnboardingScreen(
            onCreateProfile = { name, handle, bio, color, nickname, city, avatarUri, onDone, onError ->
                viewModel.saveProfile(
                    displayName = name,
                    handle = handle,
                    bio = bio,
                    avatarColorHex = color,
                    nickname = nickname,
                    city = city,
                    avatarImageUri = avatarUri
                ) { result ->
                    result.onSuccess { onDone() }
                        .onFailure { onError(it.message ?: "Could not create profile") }
                }
            }
        )
        return
    }

    val topRoute = backStack.lastOrNull()
    val copiedToastText = stringResource(R.string.profile_copied)

    val linkCopiedText = stringResource(R.string.link_copied)

    val handleCopyLink: (NoteEntity) -> Unit = { target ->
        copyPostLinkToClipboard(context, target.id)
        viewModel.emitToast(linkCopiedText)
    }

    val handleDownload: (NoteEntity, MediaItemUi?) -> Unit = { target, explicitMedia ->
        val mediaItem = explicitMedia ?: uiState.mediaByNoteId[target.id].orEmpty().firstOrNull()
        scope.launch {
            val result = MediaDownloadHelper.downloadPostWithBranding(context, target, mediaItem)
            result.onSuccess {
                viewModel.emitToast(it)
                socialViewModel.notifyDownload(
                    note = target,
                    actor = currentUser,
                    isVideo = mediaItem?.type == MediaType.VIDEO
                )
            }.onFailure { viewModel.emitToast(it.message ?: "Download failed.") }
        }
    }

    val handleToggleLike: (NoteEntity) -> Unit = { note ->
        val wasLiked = note.isLikedByMe
        viewModel.toggleLike(note)
        if (!wasLiked) {
            socialViewModel.notifyLike(note, currentUser)
        }
    }

    val handleNotificationClick: (AppNotificationUi) -> Unit = { notif ->
        if (!notif.isRead) {
            socialViewModel.markNotificationRead(notif.id)
        }
        when {
            notif.type == NotificationType.FOLLOW || notif.targetNoteId.isBlank() -> {
                if (notif.actorUid.isNotBlank() && notif.actorUid != currentUser.uid) {
                    viewModel.openRoute(ScreenRoute.UserProfile(notif.actorUid))
                }
            }
            else -> viewModel.openRoute(ScreenRoute.NoteDetail(notif.targetNoteId))
        }
    }

    val handleToggleFollowFromNotification: (AppNotificationUi) -> Unit = { notif ->
        val targetUser = uiState.allUsers.firstOrNull { it.uid == notif.actorUid }
            ?: UserProfileEntity(
                uid = notif.actorUid,
                handle = notif.actorHandle,
                displayName = notif.actorName.ifBlank { notif.actorHandle },
                bio = "",
                avatarColorHex = notif.actorAvatarColor,
                avatarUrl = notif.actorAvatarUrl
            )
        socialViewModel.toggleFollow(targetUser, currentUser)
    }

    val handleSelectTab: (MainTab) -> Unit = { tab ->
        if (tab == MainTab.CREATE) {
            viewModel.setActiveVideoKey(null)
            showCreateSheet = true
        } else {
            viewModel.selectTab(tab)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (topRoute != null) {
            when (topRoute) {
                is ScreenRoute.ComposeNote -> {
                    val editingNote = topRoute.editingNoteId?.let { id ->
                        uiState.allNotes.firstOrNull { it.id == id }
                    }
                    val existingMedia = topRoute.editingNoteId?.let { id ->
                        uiState.mediaByNoteId[id]
                    }.orEmpty()
                    ComposeNoteScreen(
                        existingNote = editingNote,
                        existingMedia = existingMedia,
                        initialReelMode = topRoute.isReelMode,
                        uploadProgress = uploadProgress,
                        onBack = { viewModel.popRoute() },
                        onSave = { title, content, category, paperStyle, visibility, keptMedia, pendingMedia, songTitle, songArtist, songAudioUri, songAudioMime, songAudioUrl, isReel, onError ->
                            viewModel.saveNote(
                                editingNoteId = topRoute.editingNoteId,
                                title = title,
                                content = content,
                                category = category,
                                paperStyle = paperStyle,
                                visibility = visibility,
                                keptExistingMedia = keptMedia,
                                pendingMedia = pendingMedia,
                                songTitle = songTitle,
                                songArtist = songArtist,
                                songAudioUri = songAudioUri,
                                songAudioMime = songAudioMime,
                                songAudioUrl = songAudioUrl,
                                existingSongStoragePath = editingNote?.songStoragePath ?: "",
                                isReel = isReel
                            ) { result ->
                                result.onFailure { onError(it.message ?: "Could not save post") }
                            }
                        }
                    )
                }

                is ScreenRoute.NoteDetail -> {
                    LaunchedEffect(topRoute.noteId) {
                        viewModel.recordNoteView(topRoute.noteId)
                    }
                    val noteFlow = remember(topRoute.noteId) {
                        viewModel.observeNoteDetail(topRoute.noteId)
                    }
                    val commentsFlow = remember(topRoute.noteId) {
                        viewModel.observeComments(topRoute.noteId)
                    }
                    val note by noteFlow.collectAsStateWithLifecycle(initialValue = null)
                    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                    NoteDetailScreen(
                        note = note,
                        comments = comments,
                        currentUserId = currentUser.uid,
                        onBack = { viewModel.popRoute() },
                        onAuthorClick = { authorId ->
                            if (authorId == currentUser.uid) {
                                viewModel.popRoute()
                                viewModel.selectTab(MainTab.PROFILE)
                            } else {
                                viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                            }
                        },
                        onLikeClick = handleToggleLike,
                        onBookmarkClick = { viewModel.toggleBookmark(it) },
                        onEditClick = { viewModel.openRoute(ScreenRoute.ComposeNote(it.id)) },
                        onDeleteConfirm = { noteId -> viewModel.deleteNote(noteId, popAfter = true) },
                        onSendComment = { body, onDone ->
                            val targetNote = note
                            viewModel.addComment(topRoute.noteId, body) {
                                if (targetNote != null) {
                                    socialViewModel.notifyComment(targetNote, currentUser, body)
                                }
                                onDone()
                            }
                        },
                        mediaItems = uiState.mediaByNoteId[topRoute.noteId].orEmpty(),
                        activeVideoKey = activeVideoKey,
                        onVideoActivated = viewModel::setActiveVideoKey,
                        onMediaClick = { items, index ->
                            viewModel.setActiveVideoKey(null)
                            fullscreenMedia = items to index
                        }
                    )
                }

                is ScreenRoute.UserProfile -> {
                    val userFlow = remember(topRoute.userId) {
                        viewModel.observeUser(topRoute.userId)
                    }
                    val user by userFlow.collectAsStateWithLifecycle(initialValue = null)
                    val userNotes = remember(uiState.allNotes, topRoute.userId) {
                        uiState.allNotes.filter { it.authorId == topRoute.userId }
                    }
                    val friendship = uiState.friendships[topRoute.userId]

                    UserProfileScreen(
                        user = user,
                        notes = userNotes,
                        friendship = friendship,
                        isCurrentUser = topRoute.userId == currentUser.uid,
                        onBack = { viewModel.popRoute() },
                        onAddFriend = { viewModel.sendFriendRequest(it) },
                        onAcceptFriend = { viewModel.acceptFriendRequest(it) },
                        onRemoveFriend = { viewModel.removeFriendship(it) },
                        onMessageClick = { target ->
                            viewModel.openRoute(ScreenRoute.ChatThread(target.uid))
                        },
                        onNoteClick = { viewModel.openRoute(ScreenRoute.NoteDetail(it.id)) },
                        onLikeClick = handleToggleLike,
                        onBookmarkClick = { viewModel.toggleBookmark(it) },
                        mediaByNoteId = uiState.mediaByNoteId,
                        activeVideoKey = activeVideoKey,
                        onVideoActivated = viewModel::setActiveVideoKey,
                        onMediaClick = { items, index ->
                            viewModel.setActiveVideoKey(null)
                            fullscreenMedia = items to index
                        },
                        isFollowing = topRoute.userId in socialState.myFollowingIds,
                        followersCount = socialState.followersCountByUser[topRoute.userId] ?: 0,
                        followingCount = socialState.followingCountByUser[topRoute.userId] ?: 0,
                        onToggleFollow = { target -> socialViewModel.toggleFollow(target, currentUser) },
                        onProfileOpened = { targetUid ->
                            socialViewModel.recordProfileView(targetUid, currentUser)
                        }
                    )
                }

                is ScreenRoute.CreateStory -> {
                    CreateStoryScreen(
                        uploadProgress = storyUploadProgress,
                        onBack = { viewModel.popRoute() },
                        onPublish = { mediaUri, mediaType, mediaMime, caption, songTitle, songArtist, audioUri, audioMime, onError ->
                            socialViewModel.publishStory(
                                author = currentUser,
                                mediaUri = mediaUri,
                                mediaType = mediaType,
                                mediaMime = mediaMime,
                                caption = caption,
                                songTitle = songTitle,
                                songArtist = songArtist,
                                audioUri = audioUri,
                                audioMime = audioMime,
                                onSuccess = { viewModel.popRoute() },
                                onError = onError
                            )
                        }
                    )
                }

                is ScreenRoute.CommunityDetail -> {
                    val community = remember(socialState.communities, topRoute.communityId) {
                        socialState.communities.firstOrNull { it.id == topRoute.communityId }
                    }
                    val membersFlow = remember(topRoute.communityId) {
                        socialViewModel.observeCommunityMemberIds(topRoute.communityId)
                    }
                    val postsFlow = remember(topRoute.communityId) {
                        socialViewModel.observeCommunityPosts(topRoute.communityId)
                    }
                    val memberIds by membersFlow.collectAsStateWithLifecycle(initialValue = emptySet())
                    val posts by postsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
                    val isMember = currentUser.uid in memberIds

                    CommunityDetailScreen(
                        community = community,
                        isMember = isMember,
                        posts = posts,
                        currentUserId = currentUser.uid,
                        onBack = { viewModel.popRoute() },
                        onToggleJoin = {
                            socialViewModel.toggleJoinCommunity(topRoute.communityId, isMember)
                        },
                        onAuthorClick = { authorId ->
                            if (authorId == currentUser.uid) {
                                viewModel.popRoute()
                                viewModel.selectTab(MainTab.PROFILE)
                            } else {
                                viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                            }
                        },
                        onAddPost = { title, content, onSuccess ->
                            socialViewModel.addCommunityPost(
                                communityId = topRoute.communityId,
                                author = currentUser,
                                title = title,
                                content = content,
                                onSuccess = onSuccess
                            )
                        },
                        onDeletePost = { postId ->
                            socialViewModel.deleteCommunityPost(topRoute.communityId, postId)
                        }
                    )
                }

                is ScreenRoute.ChatThread -> {
                    val otherFlow = remember(topRoute.otherUserId) {
                        viewModel.observeUser(topRoute.otherUserId)
                    }
                    val msgFlow = remember(topRoute.otherUserId) {
                        viewModel.observeConversation(topRoute.otherUserId)
                    }
                    val otherUser by otherFlow.collectAsStateWithLifecycle(initialValue = null)
                    val messages by msgFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                    ChatThreadScreen(
                        currentUser = currentUser,
                        otherUser = otherUser,
                        messages = messages,
                        onBack = { viewModel.popRoute() },
                        onProfileClick = { uid ->
                            viewModel.openRoute(ScreenRoute.UserProfile(uid))
                        },
                        onSendMessage = { body, onDone ->
                            viewModel.sendMessage(topRoute.otherUserId, body, onDone)
                        },
                        onMarkRead = { }
                    )
                }

                is ScreenRoute.Settings -> {
                    SettingsScreen(
                        userId = currentUser.uid,
                        securityPreferences = securityPreferences,
                        onBack = { viewModel.popRoute() },
                        onOpenEditProfile = {
                            viewModel.popRoute()
                            viewModel.selectTab(MainTab.PROFILE)
                            profileEditTrigger += 1
                        },
                        onSignOut = {
                            signOutFromGoogle(credentialManager, scope)
                        },
                        onToast = { viewModel.emitToast(it) },
                        appPreferences = appPreferences
                    )
                }

                is ScreenRoute.Notifications -> {
                    NotificationsScreen(
                        notifications = socialState.notifications,
                        followingIds = socialState.myFollowingIds,
                        onBack = { viewModel.popRoute() },
                        onNotificationClick = handleNotificationClick,
                        onMarkAllRead = { socialViewModel.markAllNotificationsRead() },
                        onDeleteNotification = { socialViewModel.deleteNotification(it) },
                        onToggleFollowFromNotification = handleToggleFollowFromNotification
                    )
                }
            }
        } else {
            val friendsCount = remember(uiState.friendships) {
                uiState.friendships.values.count { it.status == FriendshipStatus.FRIEND.name }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp
                val inboxBadgeTotal = uiState.unreadMessagesTotal + socialState.unreadNotificationsCount

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NoteCircleBottomBar(
                                selectedTab = selectedTab,
                                pendingRequests = uiState.pendingRequestsCount,
                                unreadMessages = inboxBadgeTotal,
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
                                pendingRequests = uiState.pendingRequestsCount,
                                unreadMessages = inboxBadgeTotal,
                                onSelectTab = handleSelectTab
                            )
                        }

                        Crossfade(
                            targetState = selectedTab,
                            modifier = Modifier.weight(1f),
                            label = "tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                MainTab.HOME -> {
                                    val munshiganjSuggestions = remember(
                                        uiState.allUsers,
                                        currentUser.uid,
                                        uiState.friendships,
                                        dismissedSuggestions
                                    ) {
                                        uiState.allUsers.filter { member ->
                                            member.uid != currentUser.uid &&
                                                member.uid !in dismissedSuggestions &&
                                                CitySuggestions.isMunshiganj(member.city) &&
                                                uiState.friendships[member.uid]?.status != FriendshipStatus.FRIEND.name &&
                                                uiState.friendships[member.uid]?.status != FriendshipStatus.REQUEST_RECEIVED.name
                                        }
                                    }
                                    FeedScreen(
                                        currentUser = currentUser,
                                        notes = uiState.allNotes,
                                        friendships = uiState.friendships,
                                        selectedFilter = selectedFilter,
                                        searchQuery = feedSearch,
                                        onFilterChange = viewModel::setFeedFilter,
                                        onSearchQueryChange = viewModel::setFeedSearchQuery,
                                        onOpenCompose = { viewModel.openRoute(ScreenRoute.ComposeNote()) },
                                        onNoteClick = { viewModel.openRoute(ScreenRoute.NoteDetail(it.id)) },
                                        onAuthorClick = { authorId ->
                                            if (authorId == currentUser.uid) {
                                                viewModel.selectTab(MainTab.PROFILE)
                                            } else {
                                                viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                                            }
                                        },
                                        onLikeClick = handleToggleLike,
                                        onBookmarkClick = viewModel::toggleBookmark,
                                        mediaByNoteId = uiState.mediaByNoteId,
                                        activeVideoKey = activeVideoKey,
                                        onVideoActivated = viewModel::setActiveVideoKey,
                                        onMediaClick = { items, index ->
                                            viewModel.setActiveVideoKey(null)
                                            fullscreenMedia = items to index
                                        },
                                        storyGroups = socialState.storyGroups,
                                        followingIds = socialState.myFollowingIds,
                                        onCreateStory = {
                                            viewModel.setActiveVideoKey(null)
                                            viewModel.openRoute(ScreenRoute.CreateStory)
                                        },
                                        onOpenStoryGroup = { group ->
                                            viewModel.setActiveVideoKey(null)
                                            activeStoryGroup = group
                                        },
                                        suggestedMunshiganjUsers = munshiganjSuggestions,
                                        onAddSuggestedFriend = viewModel::sendFriendRequest,
                                        onCancelSuggestedRequest = {
                                            viewModel.removeFriendship(it, "Request cancelled")
                                        },
                                        onDismissSuggestion = { viewModel.dismissSuggestion(it.uid) },
                                        onSeeAllPeopleClick = { viewModel.selectTab(MainTab.SEARCH) },
                                        onShareClick = { note -> shareTargetNote = note },
                                        onCopyLinkClick = handleCopyLink,
                                        onDownloadClick = { note -> handleDownload(note, null) },
                                        onOpenReels = { reels, index ->
                                            viewModel.setActiveVideoKey(null)
                                            reelsOverlayState = reels to index
                                        },
                                        onCreateReel = {
                                            viewModel.setActiveVideoKey(null)
                                            viewModel.openRoute(ScreenRoute.ComposeNote(isReelMode = true))
                                        },
                                        unreadNotificationsCount = socialState.unreadNotificationsCount,
                                        onOpenNotifications = {
                                            viewModel.setActiveVideoKey(null)
                                            viewModel.openRoute(ScreenRoute.Notifications)
                                        }
                                    )
                                }

                                MainTab.SEARCH -> SearchDiscoverScreen(
                                    currentUser = currentUser,
                                    allUsers = uiState.allUsers,
                                    friendships = uiState.friendships,
                                    searchQuery = peopleSearch,
                                    onSearchQueryChange = viewModel::setPeopleSearchQuery,
                                    dismissedSuggestionIds = dismissedSuggestions,
                                    onDismissSuggestion = { viewModel.dismissSuggestion(it.uid) },
                                    onUserClick = { viewModel.openRoute(ScreenRoute.UserProfile(it)) },
                                    onAcceptRequest = viewModel::acceptFriendRequest,
                                    onDeclineRequest = {
                                        viewModel.removeFriendship(it, "Request declined")
                                    },
                                    onAddFriend = viewModel::sendFriendRequest,
                                    onCancelRequest = {
                                        viewModel.removeFriendship(it, "Request cancelled")
                                    },
                                    onMessageClick = { target ->
                                        viewModel.openRoute(ScreenRoute.ChatThread(target.uid))
                                    },
                                    allNotes = uiState.allNotes,
                                    mediaByNoteId = uiState.mediaByNoteId,
                                    activeVideoKey = activeVideoKey,
                                    onVideoActivated = viewModel::setActiveVideoKey,
                                    onMediaClick = { items, index ->
                                        viewModel.setActiveVideoKey(null)
                                        fullscreenMedia = items to index
                                    },
                                    onNoteClick = { viewModel.openRoute(ScreenRoute.NoteDetail(it.id)) },
                                    onLikeClick = handleToggleLike,
                                    onBookmarkClick = viewModel::toggleBookmark,
                                    onShareClick = { note -> shareTargetNote = note },
                                    onCopyLinkClick = handleCopyLink,
                                    communities = socialState.communities,
                                    onCommunityClick = { comm ->
                                        viewModel.openRoute(ScreenRoute.CommunityDetail(comm.id))
                                    },
                                    onCreateCommunity = { name, desc, cat, color, onError, onSuccess ->
                                        socialViewModel.createCommunity(
                                            creator = currentUser,
                                            name = name,
                                            description = desc,
                                            category = cat,
                                            coverColorHex = color,
                                            onError = onError,
                                            onSuccess = {
                                                onSuccess()
                                                viewModel.openRoute(ScreenRoute.CommunityDetail(it))
                                            }
                                        )
                                    },
                                    followingIds = socialState.myFollowingIds,
                                    onToggleFollow = { target ->
                                        socialViewModel.toggleFollow(target, currentUser)
                                    }
                                )

                                MainTab.CREATE -> {
                                    // Triggered as modal bottom sheet via handleSelectTab
                                }

                                MainTab.INBOX -> MessagesScreen(
                                    currentUser = currentUser,
                                    allUsers = uiState.allUsers,
                                    friendships = uiState.friendships,
                                    conversations = uiState.conversations,
                                    onOpenChat = { otherId ->
                                        viewModel.openRoute(ScreenRoute.ChatThread(otherId))
                                    },
                                    notifications = socialState.notifications,
                                    unreadNotificationsCount = socialState.unreadNotificationsCount,
                                    followingIds = socialState.myFollowingIds,
                                    onOpenNotifications = {
                                        viewModel.openRoute(ScreenRoute.Notifications)
                                    },
                                    onNotificationClick = handleNotificationClick,
                                    onToggleFollowFromNotification = handleToggleFollowFromNotification
                                )

                                MainTab.PROFILE -> {
                                    val followers = remember(uiState.allUsers, socialState.myFollowerIds) {
                                        uiState.allUsers.filter { it.uid in socialState.myFollowerIds }
                                    }
                                    val following = remember(uiState.allUsers, socialState.myFollowingIds) {
                                        uiState.allUsers.filter { it.uid in socialState.myFollowingIds }
                                    }
                                    ProfileScreen(
                                        currentUser = currentUser,
                                        allNotes = uiState.allNotes,
                                        friendsCount = friendsCount,
                                        onNoteClick = { viewModel.openRoute(ScreenRoute.NoteDetail(it.id)) },
                                        onAuthorClick = { authorId ->
                                            if (authorId != currentUser.uid) {
                                                viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                                            }
                                        },
                                        onLikeClick = handleToggleLike,
                                        onBookmarkClick = viewModel::toggleBookmark,
                                        onCopiedToast = { viewModel.emitToast(copiedToastText) },
                                        onSignOut = {
                                            signOutFromGoogle(credentialManager, scope)
                                        },
                                        onSaveProfile = { name, handle, bio, color, nickname, city, avatarUri, onError, onSuccess ->
                                            viewModel.saveProfile(
                                                displayName = name,
                                                handle = handle,
                                                bio = bio,
                                                avatarColorHex = color,
                                                nickname = nickname,
                                                city = city,
                                                avatarImageUri = avatarUri
                                            ) { result ->
                                                result.onSuccess { onSuccess() }
                                                    .onFailure { onError(it.message ?: "Update failed") }
                                            }
                                        },
                                        mediaByNoteId = uiState.mediaByNoteId,
                                        activeVideoKey = activeVideoKey,
                                        onVideoActivated = viewModel::setActiveVideoKey,
                                        onMediaClick = { items, index ->
                                            viewModel.setActiveVideoKey(null)
                                            fullscreenMedia = items to index
                                        },
                                        followers = followers,
                                        following = following,
                                        profileViews = socialState.profileViews,
                                        onOpenSettings = { viewModel.openRoute(ScreenRoute.Settings) },
                                        openEditTrigger = profileEditTrigger,
                                        onShareClick = { note -> shareTargetNote = note },
                                        onCopyLinkClick = handleCopyLink,
                                        onDownloadClick = { note -> handleDownload(note, null) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (topRoute != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 16.dp)
            ) {
                SnackbarHost(snackbarHostState)
            }
        }

        val viewerState = fullscreenMedia
        if (viewerState != null) {
            FullscreenMediaViewer(
                mediaItems = viewerState.first,
                initialIndex = viewerState.second,
                onDismiss = { fullscreenMedia = null }
            )
        }

        val storyGroup = activeStoryGroup
        if (storyGroup != null) {
            StoryViewerOverlay(
                storyGroup = storyGroup,
                currentUserId = currentUser.uid,
                onDismiss = { activeStoryGroup = null },
                onDeleteStory = { socialViewModel.deleteStory(it) },
                onAuthorClick = { authorId ->
                    if (authorId == currentUser.uid) {
                        viewModel.selectTab(MainTab.PROFILE)
                    } else {
                        viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                    }
                }
            )
        }

        val reelsState = reelsOverlayState
        if (reelsState != null) {
            val latestReels = remember(reelsState.first, uiState.allNotes) {
                val byId = uiState.allNotes.associateBy { it.id }
                reelsState.first.map { old -> byId[old.id] ?: old }
            }
            ReelsViewerOverlay(
                reels = latestReels,
                mediaByNoteId = uiState.mediaByNoteId,
                initialIndex = reelsState.second,
                onDismiss = { reelsOverlayState = null },
                onReelViewed = viewModel::recordNoteView,
                onLikeClick = handleToggleLike,
                onCommentClick = { reel ->
                    reelsOverlayState = null
                    viewModel.openRoute(ScreenRoute.NoteDetail(reel.id))
                },
                onShareClick = { reel -> shareTargetNote = reel },
                onCopyLinkClick = handleCopyLink,
                onBookmarkClick = viewModel::toggleBookmark,
                onDownloadClick = { reel, media -> handleDownload(reel, media) },
                onAuthorClick = { authorId ->
                    reelsOverlayState = null
                    if (authorId == currentUser.uid) {
                        viewModel.selectTab(MainTab.PROFILE)
                    } else {
                        viewModel.openRoute(ScreenRoute.UserProfile(authorId))
                    }
                }
            )
        }

        if (showCreateSheet) {
            CreateContentSheet(
                onDismiss = { showCreateSheet = false },
                onCreateStory = {
                    viewModel.setActiveVideoKey(null)
                    viewModel.openRoute(ScreenRoute.CreateStory)
                },
                onCreatePhotoPost = {
                    viewModel.setActiveVideoKey(null)
                    viewModel.openRoute(ScreenRoute.ComposeNote(isReelMode = false))
                },
                onCreateReel = {
                    viewModel.setActiveVideoKey(null)
                    viewModel.openRoute(ScreenRoute.ComposeNote(isReelMode = true))
                }
            )
        }

        val noteToShare = shareTargetNote
        if (noteToShare != null) {
            val recipients = remember(
                uiState.allUsers,
                uiState.friendships,
                socialState.myFollowingIds,
                currentUser.uid
            ) {
                val friendIds = uiState.friendships
                    .filterValues { it.status == FriendshipStatus.FRIEND.name }
                    .keys
                uiState.allUsers
                    .filter { it.uid != currentUser.uid }
                    .sortedByDescending {
                        when {
                            it.uid in friendIds -> 2
                            it.uid in socialState.myFollowingIds -> 1
                            else -> 0
                        }
                    }
            }
            ShareToFriendsDialog(
                note = noteToShare,
                recipients = recipients,
                onShareToUser = { recipient ->
                    viewModel.shareNoteToFriend(
                        targetUid = recipient.uid,
                        targetName = recipient.displayName,
                        note = noteToShare
                    )
                    socialViewModel.notifyShare(noteToShare, currentUser)
                },
                onCopyLink = { handleCopyLink(noteToShare) },
                onDismiss = { shareTargetNote = null }
            )
        }
    }
}

@Composable
internal fun NoteCircleBottomBar(
    selectedTab: MainTab,
    pendingRequests: Int,
    unreadMessages: Int,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        windowInsets = WindowInsets.navigationBars
    ) {
        MainTab.entries.forEach { tab ->
            val isCreate = tab == MainTab.CREATE
            val selected = !isCreate && tab == selectedTab
            val badgeCount = when (tab) {
                MainTab.SEARCH -> pendingRequests
                MainTab.INBOX -> unreadMessages
                else -> 0
            }
            val label = stringResource(tabLabelRes(tab))
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                },
                label = if (isCreate) null else ({ Text(label) }),
                modifier = Modifier.testTag("nav_${tab.route}")
            )
        }
    }
}

@Composable
internal fun NoteCircleNavRail(
    selectedTab: MainTab,
    pendingRequests: Int,
    unreadMessages: Int,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxHeight()
            .windowInsetsPadding(WindowInsets.statusBars)
    ) {
        MainTab.entries.forEach { tab ->
            val isCreate = tab == MainTab.CREATE
            val selected = !isCreate && tab == selectedTab
            val badgeCount = when (tab) {
                MainTab.SEARCH -> pendingRequests
                MainTab.INBOX -> unreadMessages
                else -> 0
            }
            val label = stringResource(tabLabelRes(tab))
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                },
                label = if (isCreate) null else ({ Text(label) }),
                modifier = Modifier.testTag("rail_${tab.route}")
            )
        }
    }
}

@Composable
private fun TabIconWithBadge(
    tab: MainTab,
    selected: Boolean,
    badgeCount: Int
) {
    if (tab == MainTab.CREATE) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 2.dp,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = stringResource(R.string.nav_create),
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        return
    }

    val icon = when (tab) {
        MainTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
        MainTab.SEARCH -> if (selected) Icons.Filled.Search else Icons.Outlined.Search
        MainTab.CREATE -> Icons.Filled.Add
        MainTab.INBOX -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
        MainTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                    Text(badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = null)
        }
    } else {
        Icon(imageVector = icon, contentDescription = null)
    }
}

private fun tabLabelRes(tab: MainTab): Int = when (tab) {
    MainTab.HOME -> R.string.nav_home
    MainTab.SEARCH -> R.string.nav_search
    MainTab.CREATE -> R.string.nav_create
    MainTab.INBOX -> R.string.nav_inbox
    MainTab.PROFILE -> R.string.nav_profile
}
