package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteEntity
import com.example.ui.components.UserAvatar

@Composable
fun ReelsViewerOverlay(
    reels: List<NoteEntity>,
    mediaByNoteId: Map<String, List<MediaItemUi>>,
    initialIndex: Int,
    onDismiss: () -> Unit,
    onReelViewed: (String) -> Unit,
    onLikeClick: (NoteEntity) -> Unit,
    onCommentClick: (NoteEntity) -> Unit,
    onShareClick: (NoteEntity) -> Unit,
    onCopyLinkClick: (NoteEntity) -> Unit,
    onAuthorClick: (String) -> Unit,
    onBookmarkClick: (NoteEntity) -> Unit = {},
    onDownloadClick: (NoteEntity, MediaItemUi?) -> Unit = { _, _ -> }
) {
    if (reels.isEmpty()) {
        onDismiss()
        return
    }
    BackHandler(onBack = onDismiss)

    val pagerState = rememberPagerState(
        initialPage = initialIndex.coerceIn(0, reels.lastIndex),
        pageCount = { reels.size }
    )
    var isMuted by remember { mutableStateOf(false) }

    LaunchedEffect(pagerState.currentPage, reels) {
        reels.getOrNull(pagerState.currentPage)?.let { onReelViewed(it.id) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .testTag("reels_viewer_overlay")
    ) {
        VerticalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val reel = reels[page]
            val media = mediaByNoteId[reel.id].orEmpty()
            val isActive = page == pagerState.currentPage

            ReelPage(
                reel = reel,
                mediaItem = media.firstOrNull { it.type == MediaType.VIDEO } ?: media.firstOrNull(),
                isActive = isActive,
                isMuted = isMuted,
                onToggleMute = { isMuted = !isMuted },
                onLikeClick = { onLikeClick(reel) },
                onCommentClick = { onCommentClick(reel) },
                onShareClick = { onShareClick(reel) },
                onCopyLinkClick = { onCopyLinkClick(reel) },
                onBookmarkClick = { onBookmarkClick(reel) },
                onDownloadClick = { onDownloadClick(reel, media.firstOrNull { it.type == MediaType.VIDEO } ?: media.firstOrNull()) },
                onAuthorClick = { onAuthorClick(reel.authorId) }
            )
        }

        // Top Header Overlay
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.tab_reels),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.padding(start = 8.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                IconButton(onClick = { isMuted = !isMuted }) {
                    Icon(
                        imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = stringResource(R.string.cd_mute_unmute),
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("reels_close_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun ReelPage(
    reel: NoteEntity,
    mediaItem: MediaItemUi?,
    isActive: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onLikeClick: () -> Unit,
    onCommentClick: () -> Unit,
    onShareClick: () -> Unit,
    onCopyLinkClick: () -> Unit,
    onBookmarkClick: () -> Unit,
    onDownloadClick: () -> Unit,
    onAuthorClick: () -> Unit
) {
    val context = LocalContext.current
    var paused by remember(reel.id) { mutableStateOf(false) }
    var playbackSpeed by remember(reel.id) { mutableFloatStateOf(1f) }
    var showMoreMenu by remember(reel.id) { mutableStateOf(false) }

    val videoPlayer = if (isActive && mediaItem?.type == MediaType.VIDEO) {
        remember(mediaItem.url) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(mediaItem.url)))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = true
            }
        }
    } else null

    val audioPlayer = if (isActive && reel.songUrl.isNotBlank()) {
        remember(reel.songUrl) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(Uri.parse(reel.songUrl)))
                repeatMode = Player.REPEAT_MODE_ONE
                prepare()
                playWhenReady = true
            }
        }
    } else null

    LaunchedEffect(videoPlayer, isMuted, paused, playbackSpeed) {
        videoPlayer?.volume = if (isMuted || reel.songUrl.isNotBlank()) 0f else 1f
        videoPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
        videoPlayer?.playWhenReady = !paused
    }
    LaunchedEffect(audioPlayer, isMuted, paused, playbackSpeed) {
        audioPlayer?.volume = if (isMuted) 0f else 1f
        audioPlayer?.playbackParameters = PlaybackParameters(playbackSpeed)
        audioPlayer?.playWhenReady = !paused
    }

    DisposableEffect(videoPlayer, audioPlayer) {
        onDispose {
            videoPlayer?.release()
            audioPlayer?.release()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable { paused = !paused }
    ) {
        when {
            videoPlayer != null -> {
                AndroidView(
                    factory = { ctx ->
                        PlayerView(ctx).apply {
                            useController = false
                            resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                            player = videoPlayer
                        }
                    },
                    update = { it.player = videoPlayer },
                    modifier = Modifier.fillMaxSize()
                )
            }
            mediaItem != null && mediaItem.type == MediaType.IMAGE -> {
                AsyncImage(
                    model = mediaItem.url,
                    contentDescription = reel.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF102544), Color(0xFF1A3A63), Color(0xFF0A162C))
                            )
                        )
                        .padding(horizontal = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = reel.title.ifBlank { reel.content },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        maxLines = 6,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (paused) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(68.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = stringResource(R.string.cd_play_pause),
                        tint = Color.White,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }
        }

        // Bottom gradient scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )

        // Right-side vertical 5-option rail: 1. Like, 2. Comment, 3. Share, 4. Save, 5. Three-dot
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(end = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ReelActionItem(
                icon = if (reel.isLikedByMe) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                tint = if (reel.isLikedByMe) Color(0xFFFF5A5F) else Color.White,
                label = reel.likesCount.toString(),
                contentDescription = stringResource(R.string.cd_like),
                onClick = onLikeClick
            )
            ReelActionItem(
                icon = Icons.Outlined.ChatBubbleOutline,
                tint = Color.White,
                label = reel.commentsCount.toString(),
                contentDescription = stringResource(R.string.cd_comment),
                onClick = onCommentClick
            )
            ReelActionItem(
                icon = Icons.AutoMirrored.Outlined.Send,
                tint = Color.White,
                label = "Share",
                contentDescription = stringResource(R.string.cd_share),
                onClick = onShareClick
            )
            ReelActionItem(
                icon = if (reel.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                tint = if (reel.isBookmarked) Color(0xFFFBBF24) else Color.White,
                label = if (reel.isBookmarked) "Saved" else "Save",
                contentDescription = stringResource(R.string.cd_bookmark),
                onClick = onBookmarkClick
            )
            Box {
                ReelActionItem(
                    icon = Icons.Filled.MoreVert,
                    tint = Color.White,
                    label = if (playbackSpeed != 1f) "${playbackSpeed}x" else "More",
                    contentDescription = stringResource(R.string.cd_more),
                    onClick = { showMoreMenu = true }
                )
                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Download (with branding)") },
                        leadingIcon = { Icon(Icons.Outlined.Download, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onDownloadClick()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy Post URL") },
                        leadingIcon = { Icon(Icons.Outlined.Link, contentDescription = null) },
                        onClick = {
                            showMoreMenu = false
                            onCopyLinkClick()
                        }
                    )
                    HorizontalDivider()
                    listOf(0.5f, 1f, 1.25f, 1.5f, 2f).forEach { speed ->
                        val label = if (speed == 1f) "Speed: 1x (Normal)" else "Speed: ${speed}x"
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = if (playbackSpeed == speed) "$label  ✓" else label,
                                    fontWeight = if (playbackSpeed == speed) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            leadingIcon = { Icon(Icons.Outlined.Speed, contentDescription = null) },
                            onClick = {
                                playbackSpeed = speed
                                showMoreMenu = false
                            }
                        )
                    }
                }
            }
        }

        // Bottom-left Author, Caption & Song info
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(start = 16.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.clickable(onClick = onAuthorClick)
            ) {
                UserAvatar(
                    name = reel.authorName,
                    colorHex = reel.authorAvatarColor,
                    size = 40.dp,
                    borderColor = Color.White,
                    borderWidth = 1.5.dp
                )
                Column {
                    Text(
                        text = reel.authorName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "@${reel.authorHandle}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Visibility,
                                contentDescription = stringResource(R.string.cd_views),
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "${reel.viewCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }
                }
            }

            Text(
                text = if (reel.title.isNotBlank()) "${reel.title}\n${reel.content}" else reel.content,
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            if (reel.songTitle.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.55f),
                    modifier = Modifier.clickable(onClick = onToggleMute)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.MusicNote,
                            contentDescription = null,
                            tint = Color(0xFF20D3B8),
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = buildString {
                                append(reel.songTitle)
                                if (reel.songArtist.isNotBlank()) append(" · ${reel.songArtist}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReelActionItem(
    icon: ImageVector,
    tint: Color,
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White
        )
    }
}
