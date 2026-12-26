package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.UserProfileEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.UserAvatar
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun FriendsScreen(
    currentUser: UserProfileEntity,
    allUsers: List<UserProfileEntity>,
    friendships: Map<String, FriendshipEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onUserClick: (String) -> Unit,
    onAcceptRequest: (UserProfileEntity) -> Unit,
    onDeclineRequest: (UserProfileEntity) -> Unit,
    onAddFriend: (UserProfileEntity) -> Unit,
    onCancelRequest: (UserProfileEntity) -> Unit,
    onMessageClick: (UserProfileEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    val others = remember(allUsers, currentUser.uid, searchQuery) {
        allUsers.filter { user ->
            user.uid != currentUser.uid && (
                searchQuery.isBlank() ||
                    user.displayName.contains(searchQuery, ignoreCase = true) ||
                    user.handle.contains(searchQuery, ignoreCase = true) ||
                    user.bio.contains(searchQuery, ignoreCase = true)
                )
        }
    }

    val requests = remember(others, friendships) {
        others.filter { friendships[it.uid]?.status == FriendshipStatus.REQUEST_RECEIVED.name }
    }
    val myFriends = remember(others, friendships) {
        others.filter { friendships[it.uid]?.status == FriendshipStatus.FRIEND.name }
    }
    val discover = remember(others, friendships) {
        others.filter {
            val status = friendships[it.uid]?.status
            status == null || status == FriendshipStatus.REQUEST_SENT.name
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = stringResource(R.string.friends_title),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_people_hint)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Outlined.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cd_close)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("friends_search_input")
                )
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp, top = 4.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (requests.isNotEmpty()) {
                    item(key = "hdr_requests") {
                        SectionTitle(
                            title = "${stringResource(R.string.section_requests)} (${requests.size})"
                        )
                    }
                    items(requests, key = { "req_${it.uid}" }) { user ->
                        RequestUserCard(
                            user = user,
                            onUserClick = { onUserClick(user.uid) },
                            onAccept = { onAcceptRequest(user) },
                            onDecline = { onDeclineRequest(user) }
                        )
                    }
                }

                if (myFriends.isNotEmpty()) {
                    item(key = "hdr_friends") {
                        SectionTitle(
                            title = "${stringResource(R.string.section_my_friends)} (${myFriends.size})"
                        )
                    }
                    items(myFriends, key = { "fr_${it.uid}" }) { user ->
                        FriendRowCard(
                            user = user,
                            onUserClick = { onUserClick(user.uid) },
                            onMessageClick = { onMessageClick(user) }
                        )
                    }
                }

                if (discover.isNotEmpty()) {
                    item(key = "hdr_discover") {
                        SectionTitle(title = stringResource(R.string.section_discover))
                    }
                    items(discover, key = { "disc_${it.uid}" }) { user ->
                        val isRequested =
                            friendships[user.uid]?.status == FriendshipStatus.REQUEST_SENT.name
                        DiscoverUserCard(
                            user = user,
                            isRequested = isRequested,
                            onUserClick = { onUserClick(user.uid) },
                            onAddClick = { onAddFriend(user) },
                            onCancelClick = { onCancelRequest(user) }
                        )
                    }
                }

                if (requests.isEmpty() && myFriends.isEmpty() && discover.isEmpty()) {
                    item(key = "empty_people") {
                        EmptyStateView(
                            title = stringResource(R.string.empty_friends_title),
                            body = stringResource(R.string.empty_friends_body)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier.padding(top = 6.dp, start = 4.dp)
    )
}

@Composable
private fun RequestUserCard(
    user: UserProfileEntity,
    onUserClick: () -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUserClick)
            .testTag("request_card_${user.uid}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UserAvatar(name = user.displayName, colorHex = user.avatarColorHex, size = 48.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = user.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "@${user.handle}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = user.bio,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAccept,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("accept_friend_${user.uid}")
                ) {
                    Text(stringResource(R.string.action_accept))
                }
                OutlinedButton(
                    onClick = onDecline,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("decline_friend_${user.uid}")
                ) {
                    Text(stringResource(R.string.action_decline))
                }
            }
        }
    }
}

@Composable
private fun FriendRowCard(
    user: UserProfileEntity,
    onUserClick: () -> Unit,
    onMessageClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUserClick)
            .testTag("friend_card_${user.uid}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(name = user.displayName, colorHex = user.avatarColorHex, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${user.handle}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            FilledTonalButton(
                onClick = onMessageClick,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("message_friend_${user.uid}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_message))
            }
        }
    }
}

@Composable
private fun DiscoverUserCard(
    user: UserProfileEntity,
    isRequested: Boolean,
    onUserClick: () -> Unit,
    onAddClick: () -> Unit,
    onCancelClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onUserClick)
            .testTag("discover_card_${user.uid}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            UserAvatar(name = user.displayName, colorHex = user.avatarColorHex, size = 46.dp)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${user.handle}",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = user.bio,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isRequested) {
                OutlinedButton(
                    onClick = onCancelClick,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("cancel_request_${user.uid}")
                ) {
                    Text(stringResource(R.string.action_requested))
                }
            } else {
                Button(
                    onClick = onAddClick,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("add_friend_${user.uid}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.PersonAdd,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add")
                }
            }
        }
    }
}
