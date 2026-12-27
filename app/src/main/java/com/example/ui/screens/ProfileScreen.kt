package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.AddAPhoto
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.CitySuggestions
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteEntity
import com.example.data.model.ProfileViewUi
import com.example.data.model.UserProfileEntity
import com.example.ui.components.BundledArtwork
import com.example.ui.components.EmptyStateView
import com.example.ui.components.FollowListDialog
import com.example.ui.components.LocalModeNoticeCard
import com.example.ui.components.PaperNoteCard
import com.example.ui.components.ProfileViewsDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.parseColorSafe
import com.example.ui.theme.AvatarSwatches
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ProfileScreen(
    currentUser: UserProfileEntity,
    allNotes: List<NoteEntity>,
    friendsCount: Int,
    onNoteClick: (NoteEntity) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeClick: (NoteEntity) -> Unit,
    onBookmarkClick: (NoteEntity) -> Unit,
    onCopiedToast: () -> Unit,
    onSignOut: () -> Unit,
    onSaveProfile: (
        displayName: String,
        handle: String,
        bio: String,
        colorHex: String,
        nickname: String,
        city: String,
        avatarUri: Uri?,
        onResultError: (String) -> Unit,
        onSuccess: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier,
    mediaByNoteId: Map<String, List<MediaItemUi>> = emptyMap(),
    activeVideoKey: String? = null,
    onVideoActivated: (String?) -> Unit = {},
    onMediaClick: (List<MediaItemUi>, Int) -> Unit = { _, _ -> },
    followers: List<UserProfileEntity> = emptyList(),
    following: List<UserProfileEntity> = emptyList(),
    profileViews: List<ProfileViewUi> = emptyList(),
    onOpenSettings: () -> Unit = {},
    openEditTrigger: Int = 0,
    onShareClick: (NoteEntity) -> Unit = {},
    onCopyLinkClick: (NoteEntity) -> Unit = {},
    onDownloadClick: (NoteEntity) -> Unit = {},
    isGuestMode: Boolean = false,
    guestTrialStatusText: String? = null,
    onSignInFromGuest: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var isGridView by remember { mutableStateOf(true) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showViewsDialog by remember { mutableStateOf(false) }
    var followListMode by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(openEditTrigger) {
        if (openEditTrigger > 0) {
            showEditDialog = true
        }
    }

    if (showViewsDialog) {
        ProfileViewsDialog(
            views = profileViews,
            onDismiss = { showViewsDialog = false },
            onUserClick = onAuthorClick
        )
    }

    if (followListMode != null) {
        val isFollowers = followListMode == "followers"
        FollowListDialog(
            title = stringResource(if (isFollowers) R.string.stat_followers else R.string.stat_following),
            users = if (isFollowers) followers else following,
            onDismiss = { followListMode = null },
            onUserClick = onAuthorClick
        )
    }

    val myNotes = remember(allNotes, currentUser.uid) {
        allNotes.filter { it.authorId == currentUser.uid }
    }
    val myReels = remember(myNotes, mediaByNoteId) {
        myNotes.filter { note ->
            note.isReel || mediaByNoteId[note.id].orEmpty().any { it.type == MediaType.VIDEO }
        }
    }
    val savedNotes = remember(allNotes) {
        allNotes.filter { it.isBookmarked }
    }

    if (showEditDialog) {
        EditProfileDialog(
            user = currentUser,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, color, nickname, city, pickedAvatarUri, onError ->
                onSaveProfile(name, handle, bio, color, nickname, city, pickedAvatarUri, onError) {
                    showEditDialog = false
                }
            }
        )
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "profile_header") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Compact Banner with top-right Edit & Settings buttons
                    Box(modifier = Modifier.fillMaxWidth()) {
                        BundledArtwork(
                            drawableRes = R.drawable.img_profile_banner_1798301266548,
                            contentDescription = stringResource(R.string.cd_profile_banner),
                            aspectRatio = 16f / 4.8f
                        )
                        // Top-right corner Edit Profile & Settings buttons
                        Row(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 12.dp, end = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                shadowElevation = 3.dp
                            ) {
                                IconButton(
                                    onClick = { showEditDialog = true },
                                    modifier = Modifier.testTag("profile_top_edit_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_profile),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                shadowElevation = 3.dp
                            ) {
                                IconButton(
                                    onClick = onOpenSettings,
                                    modifier = Modifier.testTag("profile_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.cd_settings),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Instagram-style Row: Circular Avatar on Left + Posts / Followers / Following beside it
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clickable { showEditDialog = true }
                                    .testTag("profile_avatar_edit_trigger")
                            ) {
                                UserAvatar(
                                    name = currentUser.displayName,
                                    colorHex = currentUser.avatarColorHex,
                                    avatarUrl = currentUser.avatarUrl,
                                    size = 82.dp,
                                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                                    borderWidth = 2.dp
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.AddAPhoto,
                                            contentDescription = stringResource(R.string.action_change_photo),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.weight(1f),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ProfileStat(
                                    count = myNotes.size,
                                    label = stringResource(R.string.tab_posts)
                                )
                                ProfileStat(
                                    count = followers.size,
                                    label = stringResource(R.string.stat_followers),
                                    onClick = { followListMode = "followers" }
                                )
                                ProfileStat(
                                    count = following.size,
                                    label = stringResource(R.string.stat_following),
                                    onClick = { followListMode = "following" }
                                )
                            }
                        }

                        // Name & Nickname
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = currentUser.displayName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (currentUser.nickname.isNotBlank()) {
                                Text(
                                    text = "(${currentUser.nickname})",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Copyable Handle ID Chip + City Pill
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        val clipboard =
                                            context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(
                                            ClipData.newPlainText(
                                                "Social World ID",
                                                "@${currentUser.handle}"
                                            )
                                        )
                                        onCopiedToast()
                                    }
                                    .testTag("copy_id_chip"),
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "@${currentUser.handle}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.cd_copy_id),
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            if (currentUser.city.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LocationOn,
                                            contentDescription = null,
                                            modifier = Modifier.size(13.dp),
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                        Text(
                                            text = currentUser.city,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                }
                            }
                        }

                        // Editable Bio directly below avatar/stats/handle
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showEditDialog = true }
                                .testTag("profile_bio_edit_trigger"),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = currentUser.bio.ifBlank { stringResource(R.string.bio_empty_tap) },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (currentUser.bio.isNotBlank())
                                    MaterialTheme.colorScheme.onSurface
                                else
                                    MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            )
                        }

                        // Quick Edit & Sign Out row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEditDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Edit,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.profile_edit))
                            }
                            OutlinedButton(
                                onClick = if (isGuestMode) onSignInFromGuest else onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sign_out_button")
                            ) {
                                Text(
                                    if (isGuestMode) "Create ID / Login"
                                    else stringResource(R.string.action_sign_out)
                                )
                            }
                        }

                        // Profile Views Card
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showViewsDialog = true }
                                .testTag("profile_views_button"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${stringResource(R.string.profile_views_title)} (${profileViews.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = stringResource(R.string.profile_views_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                Text(
                                    text = "View",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }

                        if (isGuestMode && !guestTrialStatusText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = guestTrialStatusText,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = "Sign in to sync your profile & connect online.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                        )
                                    }
                                    TextButton(onClick = onSignInFromGuest) {
                                        Text("Sign In")
                                    }
                                }
                            }
                        } else {
                            LocalModeNoticeCard(modifier = Modifier.padding(top = 2.dp))
                        }

                        // Posts / Reels / Saved Switcher
                        val tabs = listOf(
                            stringResource(R.string.tab_posts),
                            stringResource(R.string.tab_reels),
                            stringResource(R.string.tab_saved)
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 4.dp)
                        ) {
                            tabs.forEachIndexed { idx, label ->
                                SegmentedButton(
                                    selected = selectedTab == idx,
                                    onClick = { selectedTab = idx },
                                    shape = SegmentedButtonDefaults.itemShape(
                                        index = idx,
                                        count = tabs.size
                                    ),
                                    modifier = Modifier.testTag("profile_tab_$idx")
                                ) {
                                    Text(label)
                                }
                            }
                        }

                        // Grid / List view toggle
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { isGridView = true },
                                modifier = Modifier.testTag("profile_grid_view_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.GridView,
                                    contentDescription = "Grid view",
                                    tint = if (isGridView) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { isGridView = false },
                                modifier = Modifier.testTag("profile_list_view_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ViewList,
                                    contentDescription = "List view",
                                    tint = if (!isGridView) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            val displayed = when (selectedTab) {
                0 -> myNotes
                1 -> myReels
                else -> savedNotes
            }
            if (displayed.isEmpty()) {
                item(key = "empty_profile_notes") {
                    EmptyStateView(
                        title = stringResource(
                            when (selectedTab) {
                                0 -> R.string.empty_my_notes_title
                                1 -> R.string.reels_empty_title
                                else -> R.string.empty_saved_title
                            }
                        ),
                        body = stringResource(
                            when (selectedTab) {
                                0 -> R.string.empty_my_notes_body
                                1 -> R.string.reels_empty_body
                                else -> R.string.empty_saved_body
                            }
                        )
                    )
                }
            } else if (isGridView) {
                val rows = displayed.chunked(3)
                items(rows, key = { row -> "${selectedTab}_grid_${row.first().id}" }) { row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        row.forEach { note ->
                            ProfilePostGridTile(
                                note = note,
                                mediaItem = mediaByNoteId[note.id].orEmpty().firstOrNull(),
                                onClick = { onNoteClick(note) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(3 - row.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(displayed, key = { "${selectedTab}_${it.id}" }) { note ->
                    PaperNoteCard(
                        note = note,
                        onNoteClick = { onNoteClick(note) },
                        onAuthorClick = { onAuthorClick(note.authorId) },
                        onLikeClick = { onLikeClick(note) },
                        onCommentClick = { onNoteClick(note) },
                        onBookmarkClick = { onBookmarkClick(note) },
                        onShareClick = { onShareClick(note) },
                        onCopyLinkClick = { onCopyLinkClick(note) },
                        onDownloadClick = { onDownloadClick(note) },
                        mediaItems = mediaByNoteId[note.id].orEmpty(),
                        activeVideoKey = activeVideoKey,
                        onVideoActivated = onVideoActivated,
                        onMediaClick = onMediaClick,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfilePostGridTile(
    note: NoteEntity,
    mediaItem: MediaItemUi?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .testTag("profile_grid_tile_${note.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                mediaItem != null -> {
                    AsyncImage(
                        model = mediaItem.url,
                        contentDescription = note.title.ifBlank { note.content },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (mediaItem.type == MediaType.VIDEO || note.isReel) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Reel",
                            tint = Color.White,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp)
                                .size(20.dp)
                        )
                    }
                }
                !note.imageUri.isNullOrBlank() -> {
                    AsyncImage(
                        model = note.imageUri,
                        contentDescription = note.title.ifBlank { note.content },
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f))
                            .padding(8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = note.title.ifBlank { note.content },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            // Subtle bottom-left view count pill
            if (note.viewCount > 0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 5.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = note.viewCount.toString(),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun ProfileStat(
    count: Int,
    label: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun EditProfileDialog(
    user: UserProfileEntity,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, Uri?, (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf(user.displayName) }
    var nickname by remember { mutableStateOf(user.nickname) }
    var handle by remember { mutableStateOf(user.handle) }
    var city by remember { mutableStateOf(user.city.ifBlank { CitySuggestions.DEFAULT_CITY }) }
    var bio by remember { mutableStateOf(user.bio) }
    var color by remember { mutableStateOf(user.avatarColorHex) }
    var pickedUri by remember { mutableStateOf<Uri?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) pickedUri = uri }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_edit)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        if (pickedUri != null) {
                            AsyncImage(
                                model = pickedUri,
                                contentDescription = stringResource(R.string.label_profile_photo),
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            UserAvatar(
                                name = name.ifBlank { user.displayName },
                                colorHex = color,
                                avatarUrl = user.avatarUrl,
                                size = 56.dp
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddAPhoto,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_change_photo))
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it.take(60)
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_display_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(30) },
                    label = { Text(stringResource(R.string.label_nickname)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = {
                        handle = it.lowercase().removePrefix("@")
                            .replace(Regex("[^a-z0-9_]"), "")
                            .take(20)
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_handle)) },
                    prefix = { Text("@", fontFamily = JetBrainsMonoFontFamily) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = city,
                    onValueChange = { city = it.take(60) },
                    label = { Text(stringResource(R.string.label_city)) },
                    leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CitySuggestions.MUNSHIGANJ_AREAS) { area ->
                        FilterChip(
                            selected = city.equals(area, ignoreCase = true),
                            onClick = { city = area },
                            label = { Text(area, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it.take(140) },
                    label = { Text(stringResource(R.string.label_bio)) },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AvatarSwatches.take(6).forEach { hex ->
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(parseColorSafe(hex))
                                .clickable { color = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (color == hex) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
                if (error != null) {
                    Text(
                        text = error!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(name, handle, bio, color, nickname, city, pickedUri) { err -> error = err }
                }
            ) {
                Text(stringResource(R.string.action_save_changes))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
