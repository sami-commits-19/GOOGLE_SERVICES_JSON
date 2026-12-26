package com.example.data.model

import android.net.Uri
import java.util.UUID

const val MAX_MEDIA_PER_NOTE = 10

enum class MediaType {
    IMAGE,
    VIDEO
}

data class MediaItemUi(
    val url: String,
    val type: MediaType,
    val storagePath: String,
    val mimeType: String
) {
    fun toCloud(): CloudMediaItem = CloudMediaItem(
        url = url,
        type = type.name,
        storagePath = storagePath,
        mimeType = mimeType
    )
}

data class PendingMedia(
    val id: String = UUID.randomUUID().toString(),
    val uri: Uri,
    val type: MediaType,
    val mimeType: String
)
