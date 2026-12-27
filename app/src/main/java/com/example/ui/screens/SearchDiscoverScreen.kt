package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CommunityUi
import com.example.data.model.FriendshipEntity
import com.example.data.model.MediaItemUi
import com.example.data.model.NoteEntity
import com.example.data.model.UserProfileEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.PaperNoteCard

@Composable
fun SearchDiscoverScreen(
    currentUser: UserProfileEntity,
    allUsers: List<UserProfileEntity>,
    friendships: Map<String, FriendshipEntity>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    dismissedSuggestionIds: Set<String>,
    onDismissSuggestion: (UserProfileEntity) -> Unit,
    onUserClick: (String) -> Unit,
    onAcceptRequest: (UserProfileEntity) -> Unit,
    onDeclineRequest: (UserProfileEntity) -> Unit,
    onAddFriend: (UserProfileEntity) -> Unit,
    onCancelRequest: (UserProfileEntity) -> Unit,
    onMessageClick: (UserProfileEntity) -> Unit,
    allNotes: List<NoteEntity>,
    mediaByNoteId: Map<String, List<MediaItemUi>>,
    activeVideoKey: String?,
    onVideoActivated: (String?) -> Unit,
    onMediaClick: (List<MediaItemUi>, Int) -> Unit,
    onNoteClick: (NoteEntity) -> Unit,
    onLikeClick: (NoteEntity) -> Unit,
    onBookmarkClick: (NoteEntity) -> Unit,
    onShareClick: (NoteEntity) -> Unit,
    onCopyLinkClick: (NoteEntity) -> Unit,
    communities: List<CommunityUi>,
    onCommunityClick: (CommunityUi) -> Unit,
    onCreateCommunity: (
        name: String,
        description: String,
        category: String,
        colorHex: String,
        onError: (String) -> Unit,
        onSuccess: () -> Unit
    ) -> Unit,
    modifier: Modifier = Modifier,
    followingIds: Set<String> = emptySet(),
    onToggleFollow: ((UserProfileEntity) -> Unit)? = null
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0=People, 1=Posts & Reels, 2=Groups
    val tabs = listOf("People", "Posts", "Groups")

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            tabs.forEachIndexed { idx, label ->
                SegmentedButton(
                    selected = selectedSection == idx,
                    onClick = { selectedSection = idx },
                    shape = SegmentedButtonDefaults.itemShape(idx, tabs.size),
                    modifier = Modifier.testTag("search_tab_$idx")
                ) {
                    Text(label)
                }
            }
        }

        when (selectedSection) {
            0 -> FriendsScreen(
                currentUser = currentUser,
                allUsers = allUsers,
                friendships = friendships,
                searchQuery = searchQuery,
                onSearchQueryChange = onSearchQueryChange,
                onUserClick = onUserClick,
                onAcceptRequest = onAcceptRequest,
                onDeclineRequest = onDeclineRequest,
                onAddFriend = onAddFriend,
                onCancelRequest = onCancelRequest,
                onMessageClick = onMessageClick,
                dismissedSuggestionIds = dismissedSuggestionIds,
                onDismissSuggestion = onDismissSuggestion,
                followingIds = followingIds,
                onToggleFollow = onToggleFollow,
                modifier = Modifier.weight(1f)
            )
            1 -> {
                val filteredPosts = remember(allNotes, searchQuery) {
                    val raw = searchQuery.trim()
                    val q = raw.removePrefix("@")
                    if (q.isEmpty()) allNotes
                    else allNotes.filter {
                        it.title.contains(raw, true) ||
                            it.content.contains(raw, true) ||
                            it.authorName.contains(raw, true) ||
                            it.authorHandle.removePrefix("@").contains(q, true) ||
                            it.songTitle.contains(raw, true)
                    }
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 680.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchQueryChange,
                            placeholder = { Text("Search posts, reels, songs or @id…") },
                            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchQueryChange("") }) {
                                        Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.cd_close))
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (filteredPosts.isEmpty()) {
                                item {
                                    EmptyStateView(
                                        title = stringResource(R.string.empty_feed_title),
                                        body = stringResource(R.string.empty_feed_body)
                                    )
                                }
                            } else {
                                items(filteredPosts, key = { it.id }) { note ->
                                    PaperNoteCard(
                                        note = note,
                                        onNoteClick = { onNoteClick(note) },
                                        onAuthorClick = { onUserClick(note.authorId) },
                                        onLikeClick = { onLikeClick(note) },
                                        onCommentClick = { onNoteClick(note) },
                                        onBookmarkClick = { onBookmarkClick(note) },
                                        onShareClick = { onShareClick(note) },
                                        onCopyLinkClick = { onCopyLinkClick(note) },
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
            else -> CommunitiesScreen(
                communities = communities,
                onCommunityClick = onCommunityClick,
                onCreateCommunity = onCreateCommunity,
                modifier = Modifier.weight(1f)
            )
        }
    }
}
