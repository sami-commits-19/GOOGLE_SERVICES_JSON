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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.Article
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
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
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.signOutFromGoogle
import com.example.data.model.FriendshipStatus
import com.example.data.model.MediaItemUi
import com.example.data.model.StoryGroupUi
import com.example.data.repository.FirestoreNoteCircleRepository
import com.example.data.repository.MediaStorageRepository
import com.example.data.repository.SocialFeaturesRepository
import com.example.ui.components.FullscreenMediaViewer
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.CommunitiesScreen
import com.example.ui.screens.CommunityDetailScreen
import com.example.ui.screens.ComposeNoteScreen
import com.example.ui.screens.CreateStoryScreen
import com.example.ui.screens.FeedScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.GoogleAuthScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NoteDetailScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.StoryViewerOverlay
import com.example.ui.screens.UserProfileScreen
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.OnlineNoteCircleViewModel
import com.example.ui.viewmodel.ScreenRoute
import com.example.ui.viewmodel.SocialFeaturesViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest

@Composable
fun NoteCircleRootApp() {
    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = firebaseUser
    if (user == null) {
        GoogleAuthScreen(
            onAuthSuccess = { firebaseUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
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
            NoteCircleOnlineShell(viewModel = viewModel, socialViewModel = socialViewModel)
        }
    }
}

@Composable
private fun NoteCircleOnlineShell(
    viewModel: OnlineNoteCircleViewModel,
    socialViewModel: SocialFeaturesViewModel
) {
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
    val socialState by socialViewModel.socialState.collectAsStateWithLifecycle()
    val storyUploadProgress by socialViewModel.storyUploadProgress.collectAsStateWithLifecycle()

    var fullscreenMedia by remember { mutableStateOf<Pair<List<MediaItemUi>, Int>?>(null) }
    var activeStoryGroup by remember { mutableStateOf<StoryGroupUi?>(null) }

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
            onCreateProfile = { name, handle, bio, color, onError ->
                viewModel.saveProfile(name, handle, bio, color) { result ->
                    result.onFailure { onError(it.message ?: "Could not create profile") }
                }
            }
        )
        return
    }

    val topRoute = backStack.lastOrNull()
    val copiedToastText = stringResource(R.string.profile_copied)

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
                        uploadProgress = uploadProgress,
                        onBack = { viewModel.popRoute() },
                        onSave = { title, content, category, paperStyle, visibility, keptMedia, pendingMedia, onError ->
                            viewModel.saveNote(
                                editingNoteId = topRoute.editingNoteId,
                                title = title,
                                content = content,
                                category = category,
                                paperStyle = paperStyle,
                                visibility = visibility,
                                keptExistingMedia = keptMedia,
                                pendingMedia = pendingMedia
                            ) { result ->
                                result.onFailure { onError(it.message ?: "Could not save note") }
                            }
                        }
                    )
                }

                is ScreenRoute.NoteDetail -> {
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
                        onLikeClick = { viewModel.toggleLike(it) },
                        onBookmarkClick = { viewModel.toggleBookmark(it) },
                        onEditClick = { viewModel.openRoute(ScreenRoute.ComposeNote(it.id)) },
                        onDeleteConfirm = { noteId -> viewModel.deleteNote(noteId, popAfter = true) },
                        onSendComment = { body, onDone ->
                            viewModel.addComment(topRoute.noteId, body, onDone)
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
                        onLikeClick = { viewModel.toggleLike(it) },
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
                        onToggleFollow = { socialViewModel.toggleFollow(it) },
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
            }
        } else {
            val friendsCount = remember(uiState.friendships) {
                uiState.friendships.values.count { it.status == FriendshipStatus.FRIEND.name }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    floatingActionButton = {
                        if (selectedTab == MainTab.FEED || selectedTab == MainTab.PROFILE) {
                            ExtendedFloatingActionButton(
                                onClick = { viewModel.openRoute(ScreenRoute.ComposeNote()) },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = null
                                    )
                                },
                                text = { Text(stringResource(R.string.action_new_note)) },
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.testTag("fab_new_note")
                            )
                        }
                    },
                    bottomBar = {
                        if (!useRail) {
                            NoteCircleBottomBar(
                                selectedTab = selectedTab,
                                pendingRequests = uiState.pendingRequestsCount,
                                unreadMessages = uiState.unreadMessagesTotal,
                                onSelectTab = viewModel::selectTab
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
                                unreadMessages = uiState.unreadMessagesTotal,
                                onSelectTab = viewModel::selectTab
                            )
                        }

                        Crossfade(
                            targetState = selectedTab,
                            modifier = Modifier.weight(1f),
                            label = "tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                MainTab.FEED -> FeedScreen(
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
                                    onLikeClick = viewModel::toggleLike,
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
                                    }
                                )

                                MainTab.FRIENDS -> FriendsScreen(
                                    currentUser = currentUser,
                                    allUsers = uiState.allUsers,
                                    friendships = uiState.friendships,
                                    searchQuery = peopleSearch,
                                    onSearchQueryChange = viewModel::setPeopleSearchQuery,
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
                                    }
                                )

                                MainTab.COMMUNITIES -> CommunitiesScreen(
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
                                    }
                                )

                                MainTab.MESSAGES -> MessagesScreen(
                                    currentUser = currentUser,
                                    allUsers = uiState.allUsers,
                                    friendships = uiState.friendships,
                                    conversations = uiState.conversations,
                                    onOpenChat = { otherId ->
                                        viewModel.openRoute(ScreenRoute.ChatThread(otherId))
                                    }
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
                                        onLikeClick = viewModel::toggleLike,
                                        onBookmarkClick = viewModel::toggleBookmark,
                                        onCopiedToast = { viewModel.emitToast(copiedToastText) },
                                        onSignOut = {
                                            signOutFromGoogle(credentialManager, scope)
                                        },
                                        onSaveProfile = { name, handle, bio, color, onError, onSuccess ->
                                            viewModel.saveProfile(name, handle, bio, color) { result ->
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
                                        profileViews = socialState.profileViews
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
    }
}

@Composable
private fun NoteCircleBottomBar(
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
            val selected = tab == selectedTab
            val badgeCount = when (tab) {
                MainTab.FRIENDS -> pendingRequests
                MainTab.MESSAGES -> unreadMessages
                else -> 0
            }
            val label = stringResource(tabLabelRes(tab))
            NavigationBarItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                },
                label = { Text(label) },
                modifier = Modifier.testTag("nav_${tab.route}")
            )
        }
    }
}

@Composable
private fun NoteCircleNavRail(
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
            val selected = tab == selectedTab
            val badgeCount = when (tab) {
                MainTab.FRIENDS -> pendingRequests
                MainTab.MESSAGES -> unreadMessages
                else -> 0
            }
            val label = stringResource(tabLabelRes(tab))
            NavigationRailItem(
                selected = selected,
                onClick = { onSelectTab(tab) },
                icon = {
                    TabIconWithBadge(tab = tab, selected = selected, badgeCount = badgeCount)
                },
                label = { Text(label) },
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
    val icon = when (tab) {
        MainTab.FEED -> if (selected) Icons.Filled.Article else Icons.Outlined.Article
        MainTab.FRIENDS -> if (selected) Icons.Filled.Group else Icons.Outlined.Group
        MainTab.COMMUNITIES -> if (selected) Icons.Filled.Groups else Icons.Outlined.Groups
        MainTab.MESSAGES -> if (selected) Icons.AutoMirrored.Filled.Chat else Icons.AutoMirrored.Outlined.Chat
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
    MainTab.FEED -> R.string.nav_feed
    MainTab.FRIENDS -> R.string.nav_friends
    MainTab.COMMUNITIES -> R.string.nav_communities
    MainTab.MESSAGES -> R.string.nav_messages
    MainTab.PROFILE -> R.string.nav_profile
}
