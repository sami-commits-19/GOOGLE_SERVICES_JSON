package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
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
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.MAX_MEDIA_PER_NOTE
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteCategories
import com.example.data.model.NoteEntity
import com.example.data.model.NoteVisibility
import com.example.data.model.PendingMedia
import com.example.ui.theme.PaperStyle

@Composable
fun ComposeNoteScreen(
    existingNote: NoteEntity?,
    existingMedia: List<MediaItemUi> = emptyList(),
    initialReelMode: Boolean = false,
    uploadProgress: Float? = null,
    onBack: () -> Unit,
    onSave: (
        title: String,
        content: String,
        category: String,
        paperStyle: String,
        visibility: String,
        keptExistingMedia: List<MediaItemUi>,
        pendingMedia: List<PendingMedia>,
        songTitle: String,
        songArtist: String,
        songAudioUri: android.net.Uri?,
        songAudioMime: String?,
        songAudioUrl: String,
        isReel: Boolean,
        onError: (String) -> Unit
    ) -> Unit
) {
    val isUploading = uploadProgress != null
    BackHandler(enabled = !isUploading, onBack = onBack)

    val context = LocalContext.current
    val darkTheme = isSystemInDarkTheme()

    var title by remember(existingNote) { mutableStateOf(existingNote?.title ?: "") }
    var content by remember(existingNote) { mutableStateOf(existingNote?.content ?: "") }
    var category by remember(existingNote) {
        mutableStateOf(existingNote?.category ?: NoteCategories.ALL.first())
    }
    var paperStyle by remember(existingNote) {
        mutableStateOf(PaperStyle.fromKey(existingNote?.paperStyle ?: PaperStyle.CREAM.key))
    }
    var visibility by remember(existingNote) {
        mutableStateOf(
            if (existingNote?.visibility == NoteVisibility.FRIENDS_ONLY.name)
                NoteVisibility.FRIENDS_ONLY
            else NoteVisibility.PUBLIC
        )
    }
    var isReel by remember(existingNote, initialReelMode) {
        mutableStateOf(existingNote?.isReel ?: initialReelMode)
    }
    var songTitle by remember(existingNote) { mutableStateOf(existingNote?.songTitle ?: "") }
    var songArtist by remember(existingNote) { mutableStateOf(existingNote?.songArtist ?: "") }
    var songUrl by remember(existingNote) { mutableStateOf(existingNote?.songUrl ?: "") }
    var pickedSongUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pickedSongMime by remember { mutableStateOf<String?>(null) }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            pickedSongUri = uri
            pickedSongMime = context.contentResolver.getType(uri)
        }
    }

    val keptMedia = remember(existingNote, existingMedia) {
        mutableStateListOf<MediaItemUi>().apply { addAll(existingMedia) }
    }
    val pendingMedia = remember(existingNote) {
        mutableStateListOf<PendingMedia>()
    }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val mediaPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(MAX_MEDIA_PER_NOTE)
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        val remaining = (MAX_MEDIA_PER_NOTE - keptMedia.size - pendingMedia.size).coerceAtLeast(0)
        uris.take(remaining).forEach { uri ->
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            val type = if (mime.startsWith("video/", ignoreCase = true)) {
                MediaType.VIDEO
            } else {
                MediaType.IMAGE
            }
            pendingMedia.add(PendingMedia(uri = uri, type = type, mimeType = mime))
        }
        errorMessage = null
    }

    val totalMediaCount = keptMedia.size + pendingMedia.size
    val canAddMoreMedia = totalMediaCount < MAX_MEDIA_PER_NOTE && !isUploading

    val canvasColor = if (darkTheme) paperStyle.darkBg else paperStyle.lightBg
    val canvasBorder = if (darkTheme) paperStyle.darkBorder else paperStyle.lightBorder

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onBack,
                        enabled = !isUploading,
                        modifier = Modifier.testTag("compose_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                    Text(
                        text = when {
                            existingNote != null -> stringResource(R.string.compose_edit_title)
                            isReel -> stringResource(R.string.create_reel_label)
                            else -> stringResource(R.string.compose_title)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                Button(
                    enabled = !isUploading,
                    onClick = {
                        onSave(
                            title,
                            content,
                            category,
                            paperStyle.key,
                            visibility.name,
                            keptMedia.toList(),
                            pendingMedia.toList(),
                            songTitle,
                            songArtist,
                            pickedSongUri,
                            pickedSongMime,
                            songUrl,
                            isReel
                        ) { err -> errorMessage = err }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .testTag("compose_submit_button")
                ) {
                    Text(
                        text = stringResource(
                            if (existingNote == null) R.string.action_post_note
                            else R.string.action_save_changes
                        )
                    )
                }
            }

            if (isUploading && uploadProgress != null) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = stringResource(R.string.uploading_media),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${(uploadProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    LinearProgressIndicator(
                        progress = { uploadProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(50))
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Live Stationery Note Surface
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = canvasColor,
                    border = BorderStroke(1.dp, canvasBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it.take(120) },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.placeholder_note_title),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            singleLine = true,
                            enabled = !isUploading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_title_input")
                        )

                        OutlinedTextField(
                            value = content,
                            onValueChange = {
                                content = it
                                errorMessage = null
                            },
                            placeholder = {
                                Text(
                                    text = stringResource(R.string.placeholder_note_body),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                                )
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            minLines = 6,
                            maxLines = 18,
                            enabled = !isUploading,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color.Transparent,
                                unfocusedBorderColor = Color.Transparent,
                                focusedContainerColor = Color.Transparent,
                                unfocusedContainerColor = Color.Transparent,
                                disabledBorderColor = Color.Transparent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("compose_body_input")
                        )

                        // Selected Photos & Videos Preview Strip
                        if (totalMediaCount > 0) {
                            LazyRow(
                                contentPadding = PaddingValues(vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(keptMedia, key = { "existing_${it.storagePath}_${it.url}" }) { item ->
                                    MediaThumbnailPreview(
                                        model = item.url,
                                        isVideo = item.type == MediaType.VIDEO,
                                        enabled = !isUploading,
                                        onRemove = { keptMedia.remove(item) }
                                    )
                                }
                                items(pendingMedia, key = { "pending_${it.id}" }) { item ->
                                    MediaThumbnailPreview(
                                        model = item.uri,
                                        isVideo = item.type == MediaType.VIDEO,
                                        enabled = !isUploading,
                                        onRemove = { pendingMedia.remove(item) }
                                    )
                                }
                            }
                        }

                        // Multi-media Zero-Permission Photo/Video Picker Button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    mediaPicker.launch(
                                        PickVisualMediaRequest(
                                            ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                        )
                                    )
                                },
                                enabled = canAddMoreMedia,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("compose_add_media_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_add_photo))
                            }
                            Text(
                                text = "$totalMediaCount / $MAX_MEDIA_PER_NOTE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = stringResource(R.string.media_limit_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                // Paper Mood Swatches
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.label_paper_style),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        PaperStyle.entries.forEach { style ->
                            val selected = style == paperStyle
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(enabled = !isUploading) { paperStyle = style }
                                    .testTag("paper_style_${style.key}")
                                    .padding(4.dp)
                            ) {
                                Surface(
                                    modifier = Modifier.size(40.dp),
                                    shape = CircleShape,
                                    color = style.swatch,
                                    border = BorderStroke(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.outline
                                    )
                                ) {
                                    if (selected) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = style.label,
                                                tint = Color(0xFF1E3A5F),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Category Chips
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.label_category),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(NoteCategories.ALL, key = { it }) { item ->
                            FilterChip(
                                selected = category == item,
                                onClick = { if (!isUploading) category = item },
                                label = { Text(item) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("compose_category_$item")
                            )
                        }
                    }
                }

                // Audience Selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.label_audience),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        NoteVisibility.entries.forEachIndexed { index, option ->
                            SegmentedButton(
                                selected = visibility == option,
                                onClick = { if (!isUploading) visibility = option },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = NoteVisibility.entries.size
                                ),
                                icon = {
                                    Icon(
                                        imageVector = if (option == NoteVisibility.PUBLIC)
                                            Icons.Outlined.Public else Icons.Outlined.Group,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.testTag("visibility_${option.name}")
                            ) {
                                Text(option.label)
                            }
                        }
                    }
                }

                // Attach Any Song Section (for Photos, Videos, Reels & Notes)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(R.string.label_add_song),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        OutlinedButton(
                            onClick = { audioPicker.launch(arrayOf("audio/*")) },
                            enabled = !isUploading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("compose_pick_song_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.MusicNote,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (pickedSongUri != null) stringResource(R.string.story_song_selected)
                                else stringResource(R.string.action_pick_song_audio)
                            )
                        }
                        OutlinedTextField(
                            value = songTitle,
                            onValueChange = { songTitle = it.take(100) },
                            label = { Text(stringResource(R.string.story_song_title_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = songArtist,
                            onValueChange = { songArtist = it.take(100) },
                            label = { Text(stringResource(R.string.story_song_artist_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = songUrl,
                            onValueChange = { songUrl = it.take(1000) },
                            label = { Text(stringResource(R.string.song_url_hint)) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // Reel Toggle
                FilterChip(
                    selected = isReel,
                    onClick = { if (!isUploading) isReel = !isReel },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    label = { Text(if (isReel) "Posting as Reel (vertical feed)" else "Post as Reel") },
                    modifier = Modifier.testTag("compose_reel_toggle")
                )

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun MediaThumbnailPreview(
    model: Any,
    isVideo: Boolean,
    enabled: Boolean,
    onRemove: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(104.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        AsyncImage(
            model = model,
            contentDescription = stringResource(
                if (isVideo) R.string.cd_media_video else R.string.cd_media_photo
            ),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )

        if (isVideo) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Videocam,
                        contentDescription = stringResource(R.string.cd_media_video),
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = stringResource(R.string.label_video),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }

        if (enabled) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.TopEnd
            ) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.68f),
                    modifier = Modifier
                        .padding(4.dp)
                        .size(24.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.action_remove_photo),
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}
