package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.MediaItemUi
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
    profileViews: List<ProfileViewUi> = emptyList()
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showViewsDialog by remember { mutableStateOf(false) }
    var followListMode by remember { mutableStateOf<String?>(null) }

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
    val savedNotes = remember(allNotes) {
        allNotes.filter { it.isBookmarked }
    }

    if (showEditDialog) {
        EditProfileDialog(
            user = currentUser,
            onDismiss = { showEditDialog = false },
            onSave = { name, handle, bio, color, onError ->
                onSaveProfile(name, handle, bio, color, onError) {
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
                    // Banner + Overlapping Avatar
                    Box(modifier = Modifier.fillMaxWidth()) {
                        BundledArtwork(
                            drawableRes = R.drawable.img_profile_banner_1798301266548,
                            contentDescription = stringResource(R.string.cd_profile_banner),
                            aspectRatio = 16f / 7f
                        )
                        UserAvatar(
                            name = currentUser.displayName,
                            colorHex = currentUser.avatarColorHex,
                            size = 86.dp,
                            borderColor = MaterialTheme.colorScheme.background,
                            borderWidth = 4.dp,
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(start = 20.dp)
                                .offset(y = 40.dp)
                        )
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 16.dp)
                                .offset(y = 52.dp)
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
                    }

                    Spacer(modifier = Modifier.height(50.dp))

                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = currentUser.displayName,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        // Copyable Handle ID Chip
                        Surface(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "NoteCircle ID",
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
                                    text = "ID: @${currentUser.handle}",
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

                        Text(
                            text = currentUser.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        Spacer(modifier = Modifier.height(4.dp))

                        // Stats Card (Notes, Followers, Following, Views)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly
                            ) {
                                ProfileStat(count = myNotes.size, label = stringResource(R.string.stat_notes))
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
                                ProfileStat(
                                    count = profileViews.size,
                                    label = stringResource(R.string.stat_views),
                                    onClick = { showViewsDialog = true }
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

                        LocalModeNoticeCard(modifier = Modifier.padding(top = 4.dp))

                        OutlinedButton(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button")
                        ) {
                            Text(stringResource(R.string.action_sign_out))
                        }

                        // My Notes / Saved Switcher
                        val tabs = listOf(
                            stringResource(R.string.tab_my_notes),
                            stringResource(R.string.tab_saved)
                        )
                        SingleChoiceSegmentedButtonRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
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
                    }
                }
            }

            val displayed = if (selectedTab == 0) myNotes else savedNotes
            if (displayed.isEmpty()) {
                item(key = "empty_profile_notes") {
                    EmptyStateView(
                        title = stringResource(
                            if (selectedTab == 0) R.string.empty_my_notes_title
                            else R.string.empty_saved_title
                        ),
                        body = stringResource(
                            if (selectedTab == 0) R.string.empty_my_notes_body
                            else R.string.empty_saved_body
                        )
                    )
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
    onSave: (String, String, String, String, (String) -> Unit) -> Unit
) {
    var name by remember { mutableStateOf(user.displayName) }
    var handle by remember { mutableStateOf(user.handle) }
    var bio by remember { mutableStateOf(user.bio) }
    var color by remember { mutableStateOf(user.avatarColorHex) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profile_edit)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        error = null
                    },
                    label = { Text(stringResource(R.string.label_display_name)) },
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
            Button(onClick = { onSave(name, handle, bio, color) { err -> error = err } }) {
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
