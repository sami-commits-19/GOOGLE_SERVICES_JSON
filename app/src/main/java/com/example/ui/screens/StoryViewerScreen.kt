package com.example.ui.screens

import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MusicNote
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MediaType
import com.example.data.model.StoryGroupUi
import com.example.data.model.StoryUi
import com.example.ui.components.UserAvatar
import com.example.ui.components.formatRelativeTime
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun StoryViewerOverlay(
    storyGroup: StoryGroupUi,
    currentUserId: String,
    onDismiss: () -> Unit,
    onDeleteStory: (StoryUi) -> Unit,
    onAuthorClick: (String) -> Unit
) {
    BackHandler { onDismiss() }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var currentIndex by remember(storyGroup.authorId) { mutableIntStateOf(0) }
    val safeStories = storyGroup.stories
    if (safeStories.isEmpty()) {
        LaunchedEffect(Unit) { onDismiss() }
        return
    }
    val story = safeStories[currentIndex.coerceIn(0, safeStories.lastIndex)]
    var isMuted by remember { mutableStateOf(false) }
    var progress by remember(story.id) { mutableFloatStateOf(0f) }

    // Dedicated Media3 player for story background song audio
    val audioPlayer = remember(story.id, story.songUrl) {
        if (story.songUrl.isNotBlank()) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(story.songUrl))
                repeatMode = Player.REPEAT_MODE_ONE
                volume = if (isMuted) 0f else 1f
                playWhenReady = true
                prepare()
            }
        } else null
    }

    DisposableEffect(audioPlayer) {
        onDispose { audioPlayer?.release() }
    }

    LaunchedEffect(isMuted, audioPlayer) {
        audioPlayer?.volume = if (isMuted) 0f else 1f
    }

    // Dedicated Media3 player for story video media
    val videoPlayer = remember(story.id, story.mediaUrl, story.mediaType) {
        if (story.mediaType == MediaType.VIDEO) {
            ExoPlayer.Builder(context).build().apply {
                setMediaItem(MediaItem.fromUri(story.mediaUrl))
                repeatMode = Player.REPEAT_MODE_ONE
                // If custom song is attached, mute raw video track to avoid double audio clash
                volume = if (isMuted || story.songUrl.isNotBlank()) 0f else 1f
                playWhenReady = true
                prepare()
            }
        } else null
    }

    DisposableEffect(videoPlayer) {
        onDispose { videoPlayer?.release() }
    }

    LaunchedEffect(isMuted, videoPlayer, story.songUrl) {
        videoPlayer?.volume = if (isMuted || story.songUrl.isNotBlank()) 0f else 1f
    }

    DisposableEffect(lifecycleOwner, audioPlayer, videoPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_PAUSE || event == Lifecycle.Event.ON_STOP) {
                audioPlayer?.playWhenReady = false
                videoPlayer?.playWhenReady = false
            } else if (event == Lifecycle.Event.ON_RESUME) {
                audioPlayer?.playWhenReady = true
                videoPlayer?.playWhenReady = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Auto-advance timer (6 seconds per photo, 12 seconds per video)
    LaunchedEffect(story.id) {
        val durationMs = if (story.mediaType == MediaType.VIDEO) 12_000L else 6_000L
        val stepMs = 60L
        var elapsed = 0L
        progress = 0f
        while (elapsed < durationMs) {
            delay(stepMs)
            elapsed += stepMs
            progress = (elapsed.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
        }
        if (currentIndex < safeStories.lastIndex) {
            currentIndex++
        } else {
            onDismiss()
        }
    }

    val spinTransition = rememberInfiniteTransition(label = "music_spin")
    val spinDegrees by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spin_deg"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("story_viewer_overlay")
    ) {
        // Media Content
        if (story.mediaType == MediaType.VIDEO && videoPlayer != null) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = videoPlayer
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                    }
                },
                update = { view -> if (view.player != videoPlayer) view.player = videoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = story.mediaUrl,
                contentDescription = stringResource(R.string.cd_media_photo),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Tap left / right zones to jump previous/next story
        Row(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (currentIndex > 0) currentIndex--
                    }
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        if (currentIndex < safeStories.lastIndex) currentIndex++ else onDismiss()
                    }
            )
        }

        // Top gradient scrim + Progress bars + Author header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                    )
                )
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                safeStories.forEachIndexed { idx, _ ->
                    val fill = when {
                        idx < currentIndex -> 1f
                        idx == currentIndex -> progress
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(fill)
                                .fillMaxHeight()
                                .background(Color.White)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable {
                        onDismiss()
                        onAuthorClick(story.authorId)
                    }
                ) {
                    UserAvatar(
                        name = story.authorName,
                        colorHex = story.authorAvatarColor,
                        size = 38.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = story.authorName,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                        Text(
                            text = formatRelativeTime(story.createdAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.8f)
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (story.songUrl.isNotBlank() || story.mediaType == MediaType.VIDEO) {
                        IconButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff
                                else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = stringResource(R.string.cd_mute_unmute),
                                tint = Color.White
                            )
                        }
                    }
                    if (story.authorId == currentUserId) {
                        IconButton(
                            onClick = {
                                onDeleteStory(story)
                                if (safeStories.size <= 1) onDismiss()
                                else currentIndex = (currentIndex - 1).coerceAtLeast(0)
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = stringResource(R.string.story_delete),
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White
                        )
                    }
                }
            }
        }

        // Bottom caption + spinning music pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                    )
                )
                .padding(horizontal = 18.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (story.caption.isNotBlank()) {
                Text(
                    text = story.caption,
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White
                )
            }
            if (story.songTitle.isNotBlank()) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.62f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.MusicNote,
                            contentDescription = stringResource(R.string.cd_music_playing),
                            tint = Color(0xFFFFB547),
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer { rotationZ = spinDegrees }
                        )
                        Text(
                            text = if (story.songArtist.isNotBlank()) "${story.songTitle} · ${story.songArtist}" else story.songTitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}
