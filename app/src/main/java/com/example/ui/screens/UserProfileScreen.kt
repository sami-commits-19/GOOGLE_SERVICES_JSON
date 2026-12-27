package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material3.Surface
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MediaItemUi
import com.example.data.model.NoteEntity
import com.example.data.model.UserProfileEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PaperNoteCard
import com.example.ui.components.UserAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun UserProfileScreen(
    user: UserProfileEntity?,
    notes: List<NoteEntity>,
    friendship: FriendshipEntity?,
    isCurrentUser: Boolean,
    onBack: () -> Unit,
    onAddFriend: (UserProfileEntity) -> Unit,
    onAcceptFriend: (UserProfileEntity) -> Unit,
    onRemoveFriend: (UserProfileEntity) -> Unit,
    onMessageClick: (UserProfileEntity) -> Unit,
    onNoteClick: (NoteEntity) -> Unit,
    onLikeClick: (NoteEntity) -> Unit,
    onBookmarkClick: (NoteEntity) -> Unit,
    mediaByNoteId: Map<String, List<MediaItemUi>> = emptyMap(),
    activeVideoKey: String? = null,
    onVideoActivated: (String?) -> Unit = {},
    onMediaClick: (List<MediaItemUi>, Int) -> Unit = { _, _ -> },
    isFollowing: Boolean = false,
    followersCount: Int = 0,
    followingCount: Int = 0,
    onToggleFollow: (UserProfileEntity) -> Unit = {},
    onProfileOpened: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(user?.uid) {
        if (user != null && !isCurrentUser) {
            onProfileOpened(user.uid)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("user_profile_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back)
                    )
                }
                Text(
                    text = user?.let { "@${it.handle}" } ?: "Profile",
                    style = MaterialTheme.typography.titleMedium,
                    fontFamily = JetBrainsMonoFontFamily
                )
            }

            if (user == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Profile not found.")
                }
                return@Column
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(key = "user_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserAvatar(
                            name = user.displayName,
                            colorHex = user.avatarColorHex,
                            avatarUrl = user.avatarUrl,
                            size = 84.dp
                        )
                        Text(
                            text = if (user.nickname.isNotBlank()) "${user.displayName} (${user.nickname})"
                            else user.displayName,
                            style = MaterialTheme.typography.headlineMedium
                        )
                        Text(
                            text = "@${user.handle}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (user.city.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LocationOn,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = user.city,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        if (user.bio.isNotBlank()) {
                            Text(
                                text = user.bio,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = followersCount.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.stat_followers),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = followingCount.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = stringResource(R.string.stat_following),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (!isCurrentUser) {
                            Spacer(modifier = Modifier.height(6.dp))
                            // Primary Instagram/TikTok-style Follow button
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { onToggleFollow(user) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("follow_button")
                                ) {
                                    Text(stringResource(R.string.action_following))
                                }
                            } else {
                                Button(
                                    onClick = { onToggleFollow(user) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("follow_button")
                                ) {
                                    Text(stringResource(R.string.action_follow))
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                when (friendship?.status) {
                                    FriendshipStatus.FRIEND.name -> {
                                        OutlinedButton(
                                            onClick = { onRemoveFriend(user) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonRemove,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.action_friends))
                                        }
                                    }
                                    FriendshipStatus.REQUEST_RECEIVED.name -> {
                                        Button(
                                            onClick = { onAcceptFriend(user) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(stringResource(R.string.action_accept))
                                        }
                                    }
                                    FriendshipStatus.REQUEST_SENT.name -> {
                                        OutlinedButton(
                                            onClick = { onRemoveFriend(user) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(stringResource(R.string.action_requested))
                                        }
                                    }
                                    else -> {
                                        Button(
                                            onClick = { onAddFriend(user) },
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.PersonAdd,
                                                contentDescription = null,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(stringResource(R.string.action_add_friend))
                                        }
                                    }
                                }

                                FilledTonalButton(
                                    onClick = { onMessageClick(user) },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.action_message))
                                }
                            }
                        }
                    }
                }

                item(key = "notes_header") {
                    Text(
                        text = "Shared Notes (${notes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                if (notes.isEmpty()) {
                    item(key = "no_notes") {
                        EmptyStateView(
                            title = "No visible notes yet",
                            body = "When ${user.displayName.substringBefore(" ")} shares a note, it will appear here."
                        )
                    }
                } else {
                    items(notes, key = { it.id }) { note ->
                        PaperNoteCard(
                            note = note,
                            onNoteClick = { onNoteClick(note) },
                            onAuthorClick = {},
                            onLikeClick = { onLikeClick(note) },
                            onCommentClick = { onNoteClick(note) },
                            onBookmarkClick = { onBookmarkClick(note) },
                            mediaItems = mediaByNoteId[note.id].orEmpty(),
                            activeVideoKey = activeVideoKey,
                            onVideoActivated = onVideoActivated,
                            onMediaClick = onMediaClick
                        )
                    }
                }
            }
        }
    }
}
