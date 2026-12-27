package com.example.util

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.data.model.MediaItemUi
import com.example.data.model.MediaType
import com.example.data.model.NoteEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.net.HttpURLConnection
import java.net.URL

object MediaDownloadHelper {

    suspend fun downloadPostWithBranding(
        context: Context,
        note: NoteEntity,
        mediaItem: MediaItemUi?
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val safeHandle = note.authorHandle.ifBlank { "user" }.replace(Regex("[^a-zA-Z0-9_]"), "")
            val watermarkText = "Social World  ·  @$safeHandle"

            when {
                mediaItem?.type == MediaType.VIDEO -> {
                    val fileName = "SocialWorld_${safeHandle}_${System.currentTimeMillis()}.mp4"
                    downloadVideoToGallery(context, mediaItem.url, fileName)
                    "Video saved as $fileName"
                }
                mediaItem?.type == MediaType.IMAGE -> {
                    val sourceBitmap = loadBitmap(context, mediaItem.url)
                        ?: error("Could not load photo to download.")
                    val branded = applyBrandingWatermark(sourceBitmap, watermarkText)
                    val fileName = "SocialWorld_${safeHandle}_${System.currentTimeMillis()}.jpg"
                    saveBitmapToGallery(context, branded, fileName)
                    "Photo saved with $watermarkText watermark!"
                }
                else -> {
                    val cardBitmap = renderBrandedTextCard(note, watermarkText)
                    val fileName = "SocialWorld_${safeHandle}_${System.currentTimeMillis()}.jpg"
                    saveBitmapToGallery(context, cardBitmap, fileName)
                    "Post card saved with $watermarkText watermark!"
                }
            }
        }
    }

    private suspend fun loadBitmap(context: Context, url: String): Bitmap? {
        val loader = ImageLoader(context)
        val req = ImageRequest.Builder(context)
            .data(url)
            .allowHardware(false)
            .build()
        val result = loader.execute(req)
        return (result as? SuccessResult)?.drawable?.let { drawable ->
            (drawable as? BitmapDrawable)?.bitmap
        }
    }

    private fun applyBrandingWatermark(source: Bitmap, watermarkText: String): Bitmap {
        val mutable = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(mutable)
        val w = mutable.width.toFloat()
        val h = mutable.height.toFloat()

        val textSize = (w * 0.032f).coerceIn(22f, 44f)
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            this.textSize = textSize
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            setShadowLayer(4f, 0f, 1.5f, Color.argb(180, 0, 0, 0))
        }
        val textWidth = textPaint.measureText(watermarkText)
        val padH = textSize * 0.85f
        val padV = textSize * 0.45f
        val margin = (w * 0.032f).coerceIn(18f, 42f)

        val pillRight = w - margin
        val pillBottom = h - margin
        val pillLeft = (pillRight - textWidth - padH * 2f).coerceAtLeast(margin)
        val pillTop = pillBottom - textSize - padV * 2f

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(175, 16, 37, 68)
        }
        val radius = (pillBottom - pillTop) / 2f
        canvas.drawRoundRect(RectF(pillLeft, pillTop, pillRight, pillBottom), radius, radius, bgPaint)

        val baseline = pillTop + padV + textSize * 0.82f
        canvas.drawText(watermarkText, pillLeft + padH, baseline, textPaint)
        return mutable
    }

    private fun renderBrandedTextCard(note: NoteEntity, watermarkText: String): Bitmap {
        val size = 1080
        val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val bgPaint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                Color.parseColor("#8B51FB"),
                Color.parseColor("#FD8A47"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), bgPaint)

        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(235, 255, 255, 255)
        }
        canvas.drawRoundRect(RectF(72f, 120f, size - 72f, size - 150f), 44f, 44f, cardPaint)

        val bodyText = buildString {
            if (note.title.isNotBlank()) {
                append(note.title)
                append("\n\n")
            }
            append(note.content)
        }.take(420)

        val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#182230")
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val layoutWidth = size - 220
        val staticLayout = StaticLayout.Builder
            .obtain(bodyText, 0, bodyText.length, textPaint, layoutWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(10f, 1.0f)
            .build()

        canvas.save()
        val textTop = (size - staticLayout.height) / 2f - 18f
        canvas.translate(110f, textTop.coerceAtLeast(160f))
        staticLayout.draw(canvas)
        canvas.restore()

        return applyBrandingWatermark(bitmap, watermarkText)
    }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap, fileName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/SocialWorld")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create gallery file.")
        resolver.openOutputStream(uri)?.use { out: OutputStream ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
        } ?: error("Could not write image file.")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Images.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
    }

    private fun downloadVideoToGallery(context: Context, urlString: String, fileName: String) {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/SocialWorld")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val targetUri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values)
            ?: error("Could not create video file.")
        try {
            val inputStream = if (urlString.startsWith("content://") || urlString.startsWith("file://")) {
                resolver.openInputStream(Uri.parse(urlString))
            } else {
                val conn = URL(urlString).openConnection() as HttpURLConnection
                conn.connectTimeout = 15_000
                conn.readTimeout = 30_000
                conn.connect()
                conn.inputStream
            } ?: error("Could not open video stream.")

            inputStream.use { input ->
                resolver.openOutputStream(targetUri)?.use { output ->
                    input.copyTo(output, bufferSize = 8192)
                } ?: error("Could not write video file.")
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(targetUri, values, null, null)
            }
        } catch (e: Exception) {
            resolver.delete(targetUri, null, null)
            throw e
        }
    }
}
