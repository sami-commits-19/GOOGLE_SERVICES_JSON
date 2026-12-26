package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.StoryGroupUi
import com.example.data.model.UserProfileEntity

@Composable
fun StoryRingBar(
    currentUser: UserProfileEntity,
    storyGroups: List<StoryGroupUi>,
    onCreateStory: () -> Unit,
    onOpenStoryGroup: (StoryGroupUi) -> Unit,
    modifier: Modifier = Modifier
) {
    val myStoryGroup = storyGroups.firstOrNull { it.authorId == currentUser.uid }
    val otherGroups = storyGroups.filter { it.authorId != currentUser.uid }

    val storyRingBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFFFF6B4A),
            Color(0xFFFFB547),
            Color(0xFF2DD4BF)
        )
    )

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Your Story bubble
        item(key = "my_story_bubble") {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable {
                        if (myStoryGroup != null) onOpenStoryGroup(myStoryGroup)
                        else onCreateStory()
                    }
                    .testTag("story_bubble_self")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .then(
                                if (myStoryGroup != null) Modifier.border(2.5.dp, storyRingBrush, CircleShape)
                                else Modifier.border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                            )
                            .padding(4.dp)
                    ) {
                        UserAvatar(
                            name = currentUser.displayName,
                            colorHex = currentUser.avatarColorHex,
                            size = 54.dp
                        )
                    }

                    // "+" add story badge
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .size(22.dp)
                            .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                            .clickable(onClick = onCreateStory)
                            .testTag("story_add_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = stringResource(R.string.cd_add_story),
                                tint = MaterialTheme.colorScheme.onSecondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.your_story),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Other people's active stories
        items(otherGroups, key = { it.authorId }) { group ->
            val hasMusic = group.stories.any { it.songTitle.isNotBlank() || it.songUrl.isNotBlank() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(72.dp)
                    .clickable { onOpenStoryGroup(group) }
                    .testTag("story_bubble_${group.authorId}")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .border(2.5.dp, storyRingBrush, CircleShape)
                            .padding(4.dp)
                    ) {
                        UserAvatar(
                            name = group.authorName,
                            colorHex = group.authorAvatarColor,
                            size = 54.dp
                        )
                    }
                    if (hasMusic) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(20.dp)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.MusicNote,
                                    contentDescription = stringResource(R.string.cd_music_playing),
                                    tint = Color.White,
                                    modifier = Modifier.size(12.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = group.authorName.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
