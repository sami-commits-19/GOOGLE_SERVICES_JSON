package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Shuffle
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MediaItemUi
import com.example.data.model.NoteCategories
import com.example.data.model.NoteEntity
import com.example.data.model.StoryGroupUi
import com.example.data.model.UserProfileEntity
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MunshiganjSuggestionsCarousel
import com.example.data.model.MediaType
import com.example.ui.components.PaperNoteCard
import com.example.ui.components.PoetryQuotesSection
import com.example.ui.components.StoryRingBar
import com.example.ui.components.UserAvatar
import kotlin.random.Random

@Composable
fun FeedScreen(
    currentUser: UserProfileEntity,
    notes: List<NoteEntity>,
    friendships: Map<String, FriendshipEntity>,
    selectedFilter: String,
    searchQuery: String,
    onFilterChange: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onOpenCompose: () -> Unit,
    onNoteClick: (NoteEntity) -> Unit,
    onAuthorClick: (String) -> Unit,
    onLikeClick: (NoteEntity) -> Unit,
    onBookmarkClick: (NoteEntity) -> Unit,
    modifier: Modifier = Modifier,
    mediaByNoteId: Map<String, List<MediaItemUi>> = emptyMap(),
    activeVideoKey: String? = null,
    onVideoActivated: (String?) -> Unit = {},
    onMediaClick: (List<MediaItemUi>, Int) -> Unit = { _, _ -> },
    storyGroups: List<StoryGroupUi> = emptyList(),
    followingIds: Set<String> = emptySet(),
    onCreateStory: () -> Unit = {},
    onOpenStoryGroup: (StoryGroupUi) -> Unit = {},
    suggestedMunshiganjUsers: List<UserProfileEntity> = emptyList(),
    onAddSuggestedFriend: (UserProfileEntity) -> Unit = {},
    onCancelSuggestedRequest: (UserProfileEntity) -> Unit = {},
    onDismissSuggestion: (UserProfileEntity) -> Unit = {},
    onSeeAllPeopleClick: () -> Unit = {},
    onShareClick: (NoteEntity) -> Unit = {},
    onCopyLinkClick: (NoteEntity) -> Unit = {},
    onDownloadClick: (NoteEntity) -> Unit = {},
    onOpenReels: (List<NoteEntity>, Int) -> Unit = { _, _ -> },
    onCreateReel: () -> Unit = {},
    unreadNotificationsCount: Int = 0,
    onOpenNotifications: () -> Unit = {}
) {
    var shuffleSeed by remember { mutableIntStateOf(Random.nextInt()) }
    val filters = remember { listOf("For You", "Reels", "Following", "Friends", "Saved") + NoteCategories.ALL }

    val reelNotes = remember(notes, mediaByNoteId, shuffleSeed) {
        notes.filter { note ->
            note.isReel || mediaByNoteId[note.id].orEmpty().any { it.type == MediaType.VIDEO }
        }.shuffled(Random(shuffleSeed))
    }

    val filteredNotes = remember(notes, friendships, followingIds, selectedFilter, searchQuery, currentUser.uid, shuffleSeed, mediaByNoteId) {
        val friendIds = friendships
            .filterValues { it.status == FriendshipStatus.FRIEND.name }
            .keys
        val base = notes.filter { note ->
            val matchesFilter = when (selectedFilter) {
                "For You", "All" -> true
                "Reels" -> note.isReel || mediaByNoteId[note.id].orEmpty().any { it.type == MediaType.VIDEO }
                "Following" -> note.authorId in followingIds || note.authorId == currentUser.uid
                "Friends" -> note.authorId in friendIds || note.authorId == currentUser.uid
                "Saved" -> note.isBookmarked
                else -> note.category.equals(selectedFilter, ignoreCase = true)
            }
            val matchesQuery = searchQuery.isBlank() ||
                note.title.contains(searchQuery, ignoreCase = true) ||
                note.content.contains(searchQuery, ignoreCase = true) ||
                note.authorName.contains(searchQuery, ignoreCase = true) ||
                note.authorHandle.contains(searchQuery, ignoreCase = true) ||
                note.songTitle.contains(searchQuery, ignoreCase = true)
            matchesFilter && matchesQuery
        }
        if (selectedFilter == "For You" && searchQuery.isBlank()) {
            base.shuffled(Random(shuffleSeed))
        } else {
            base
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
            // Editorial Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Hello, ${currentUser.displayName.substringBefore(" ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier.testTag("feed_notifications_button")
                ) {
                    if (unreadNotificationsCount > 0) {
                        BadgedBox(
                            badge = {
                                Badge(containerColor = MaterialTheme.colorScheme.secondary) {
                                    Text(
                                        text = if (unreadNotificationsCount > 99) "99+"
                                        else unreadNotificationsCount.toString()
                                    )
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Notifications,
                            contentDescription = stringResource(R.string.cd_notifications),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 24h Story Rings Row (Instagram / TikTok style)
                item(key = "story_rings_bar") {
                    StoryRingBar(
                        currentUser = currentUser,
                        storyGroups = storyGroups,
                        onCreateStory = onCreateStory,
                        onOpenStoryGroup = onOpenStoryGroup
                    )
                }

                // Quick Composer Teaser
                item(key = "composer_teaser") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp)
                            .clickable(onClick = onOpenCompose)
                            .testTag("feed_composer_teaser"),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 1.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                name = currentUser.displayName,
                                colorHex = currentUser.avatarColorHex,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.feed_composer_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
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
                                        imageVector = Icons.Outlined.EditNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Post",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Category Chips
                item(key = "filter_chips") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filters, key = { it }) { filter ->
                            val selected = filter == selectedFilter
                            FilterChip(
                                selected = selected,
                                onClick = { onFilterChange(filter) },
                                label = {
                                    Text(
                                        text = filter,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("filter_chip_$filter")
                            )
                        }
                    }
                }

                // Famous Poetry Quotes Grid (shown on For You, Poem, and Quote filters)
                if (searchQuery.isBlank() && (selectedFilter == "For You" || selectedFilter == "Poem" || selectedFilter == "Quote")) {
                    item(key = "poetry_quotes_grid") {
                        PoetryQuotesSection(
                            defaultExpanded = selectedFilter == "Poem" || selectedFilter == "Quote"
                        )
                    }
                }

                // Random Bangladesh Reels Showcase Strip (shown once reels or posts exist)
                if (searchQuery.isBlank() && notes.isNotEmpty()) {
                    item(key = "random_reels_strip") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.reels_section_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                TextButton(
                                    onClick = { shuffleSeed = Random.nextInt() },
                                    modifier = Modifier.testTag("reels_shuffle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Shuffle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.reels_shuffle))
                                }
                            }

                            if (reelNotes.isEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.reels_empty_title),
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = stringResource(R.string.reels_empty_body),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            onClick = onCreateReel,
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier.testTag("empty_reels_upload_cta")
                                        ) {
                                            Text(stringResource(R.string.reels_upload_cta))
                                        }
                                    }
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    itemsIndexed(reelNotes, key = { _, item -> "reel_${item.id}" }) { idx, reel ->
                                        val previewMedia = mediaByNoteId[reel.id].orEmpty().firstOrNull()
                                        Surface(
                                            shape = RoundedCornerShape(18.dp),
                                            color = Color(0xFF102544),
                                            modifier = Modifier
                                                .width(138.dp)
                                                .height(210.dp)
                                                .clip(RoundedCornerShape(18.dp))
                                                .clickable { onOpenReels(reelNotes, idx) }
                                                .testTag("reel_card_${reel.id}")
                                        ) {
                                            Box(modifier = Modifier.fillMaxSize()) {
                                                if (previewMedia != null) {
                                                    AsyncImage(
                                                        model = previewMedia.url,
                                                        contentDescription = reel.title,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                }
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxSize()
                                                        .background(
                                                            Brush.verticalGradient(
                                                                listOf(
                                                                    Color.Transparent,
                                                                    Color.Black.copy(alpha = 0.78f)
                                                                )
                                                            )
                                                        )
                                                )
                                                Icon(
                                                    imageVector = Icons.Filled.PlayArrow,
                                                    contentDescription = null,
                                                    tint = Color.White,
                                                    modifier = Modifier
                                                        .align(Alignment.Center)
                                                        .size(34.dp)
                                                )
                                                Column(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomStart)
                                                        .padding(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                                ) {
                                                    Text(
                                                        text = reel.title.ifBlank { reel.authorName },
                                                        style = MaterialTheme.typography.labelMedium,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = Color.White,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Outlined.Visibility,
                                                            contentDescription = null,
                                                            tint = Color.White.copy(alpha = 0.85f),
                                                            modifier = Modifier.size(13.dp)
                                                        )
                                                        Text(
                                                            text = reel.viewCount.toString(),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Color.White.copy(alpha = 0.85f)
                                                        )
                                                        if (reel.songTitle.isNotBlank()) {
                                                            Icon(
                                                                imageVector = Icons.Outlined.MusicNote,
                                                                contentDescription = null,
                                                                tint = Color(0xFF20D3B8),
                                                                modifier = Modifier.size(13.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Inline Facebook-style Munshiganj friend suggestions tray
                if (suggestedMunshiganjUsers.isNotEmpty() && searchQuery.isBlank()) {
                    item(key = "feed_munshiganj_suggestions") {
                        MunshiganjSuggestionsCarousel(
                            title = stringResource(R.string.section_munshiganj_feed),
                            suggestedUsers = suggestedMunshiganjUsers,
                            friendships = friendships,
                            onUserClick = onAuthorClick,
                            onAddFriend = onAddSuggestedFriend,
                            onCancelRequest = onCancelSuggestedRequest,
                            onDismissSuggestion = onDismissSuggestion,
                            showEmptyNotice = false,
                            onSeeAllClick = onSeeAllPeopleClick
                        )
                    }
                }

                if (notes.isEmpty() && searchQuery.isBlank()) {
                    item(key = "empty_home_create_first") {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp)
                                .testTag("home_create_first_post_card")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 34.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(20.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(64.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Create your first post",
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Share a story, photo, video, or reel with your favorite song on Social World.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                                Button(
                                    onClick = onOpenCompose,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("home_create_first_post_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Create your first post")
                                }
                            }
                        }
                    }
                } else if (filteredNotes.isEmpty()) {
                    item(key = "empty_feed") {
                        EmptyStateView(
                            title = stringResource(R.string.empty_feed_title),
                            body = stringResource(R.string.empty_feed_body)
                        )
                    }
                } else {
                    items(filteredNotes, key = { it.id }) { note ->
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

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(8.dp))
                }
            }
        }
    }
}
