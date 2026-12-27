package com.example.auth

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.ceil

data class GuestTrialStatus(
    val startedAtMs: Long,
    val remainingMs: Long,
    val isExpired: Boolean,
    val remainingDays: Int,
    val remainingHours: Int,
    val progressFraction: Float
)

data class GuestDraftNote(
    val id: String,
    val text: String,
    val createdAtMs: Long
)

/**
 * Tracks the persistent 7-day guest trial window and local guest draft notes.
 * Does not use Firebase anonymous auth; online cloud features require Google or Phone login.
 */
class GuestTrialManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Reads the current trial status without starting a new trial if one hasn't started yet.
     */
    fun getStatus(nowMs: Long = System.currentTimeMillis()): GuestTrialStatus {
        val startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        if (startedAt <= 0L) {
            return GuestTrialStatus(
                startedAtMs = 0L,
                remainingMs = TRIAL_DURATION_MS,
                isExpired = false,
                remainingDays = TRIAL_DAYS,
                remainingHours = TRIAL_DAYS * 24,
                progressFraction = 1f
            )
        }
        val effectiveNow = resolveAndPersistEffectiveNow(nowMs)
        return computeStatus(startedAt, effectiveNow)
    }

    /**
     * Starts the 7-day guest trial clock on first use (never resets once set)
     * and returns the current trial status.
     */
    fun getOrStartTrial(nowMs: Long = System.currentTimeMillis()): GuestTrialStatus {
        var startedAt = prefs.getLong(KEY_STARTED_AT, 0L)
        if (startedAt <= 0L) {
            startedAt = nowMs
            prefs.edit()
                .putLong(KEY_STARTED_AT, startedAt)
                .putLong(KEY_LAST_SEEN_AT, nowMs)
                .apply()
        }
        val effectiveNow = resolveAndPersistEffectiveNow(nowMs)
        return computeStatus(startedAt, effectiveNow)
    }

    fun getDraftNotes(): List<GuestDraftNote> {
        val raw = prefs.getString(KEY_DRAFT_NOTES, null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id")
                    val text = obj.optString("text")
                    val createdAt = obj.optLong("createdAtMs", 0L)
                    if (id.isNotBlank() && text.isNotBlank()) {
                        add(GuestDraftNote(id = id, text = text, createdAtMs = createdAt))
                    }
                }
            }.sortedByDescending { it.createdAtMs }
        }.getOrDefault(emptyList())
    }

    fun addDraftNote(text: String, nowMs: Long = System.currentTimeMillis()): List<GuestDraftNote> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return getDraftNotes()
        val updated = buildList {
            add(
                GuestDraftNote(
                    id = UUID.randomUUID().toString(),
                    text = trimmed.take(2000),
                    createdAtMs = nowMs
                )
            )
            addAll(getDraftNotes())
        }.take(50)
        persistDraftNotes(updated)
        return updated
    }

    fun deleteDraftNote(noteId: String): List<GuestDraftNote> {
        val updated = getDraftNotes().filterNot { it.id == noteId }
        persistDraftNotes(updated)
        return updated
    }

    private fun persistDraftNotes(notes: List<GuestDraftNote>) {
        val array = JSONArray()
        notes.forEach { note ->
            val obj = JSONObject().apply {
                put("id", note.id)
                put("text", note.text)
                put("createdAtMs", note.createdAtMs)
            }
            array.put(obj)
        }
        prefs.edit().putString(KEY_DRAFT_NOTES, array.toString()).apply()
    }

    fun getGuestProfile(): GuestProfileData {
        val raw = prefs.getString(KEY_GUEST_PROFILE, null) ?: return GuestProfileData()
        return runCatching {
            val obj = JSONObject(raw)
            GuestProfileData(
                displayName = obj.optString("displayName", "Guest User").ifBlank { "Guest User" },
                nickname = obj.optString("nickname", ""),
                handle = obj.optString("handle", "guest_user").ifBlank { "guest_user" },
                bio = obj.optString("bio", ""),
                city = obj.optString("city", "Munshiganj"),
                avatarColorHex = obj.optString("avatarColorHex", "#1E3A5F"),
                avatarUri = obj.optString("avatarUri", "")
            )
        }.getOrDefault(GuestProfileData())
    }

    fun saveGuestProfile(profile: GuestProfileData) {
        val obj = JSONObject().apply {
            put("displayName", profile.displayName.trim().ifBlank { "Guest User" })
            put("nickname", profile.nickname.trim())
            put("handle", profile.handle.trim().ifBlank { "guest_user" })
            put("bio", profile.bio.trim())
            put("city", profile.city.trim())
            put("avatarColorHex", profile.avatarColorHex.ifBlank { "#1E3A5F" })
            put("avatarUri", profile.avatarUri.trim())
        }
        prefs.edit().putString(KEY_GUEST_PROFILE, obj.toString()).apply()
    }

    fun getGuestPosts(): List<GuestLocalPost> {
        val raw = prefs.getString(KEY_GUEST_POSTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val mediaArr = obj.optJSONArray("media") ?: JSONArray()
                    val media = buildList {
                        for (j in 0 until mediaArr.length()) {
                            val m = mediaArr.getJSONObject(j)
                            val uri = m.optString("url")
                            if (uri.isNotBlank()) {
                                add(
                                    GuestLocalMedia(
                                        id = m.optString("id", UUID.randomUUID().toString()),
                                        url = uri,
                                        isVideo = m.optBoolean("isVideo", false)
                                    )
                                )
                            }
                        }
                    }
                    add(
                        GuestLocalPost(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            title = obj.optString("title", ""),
                            content = obj.optString("content", ""),
                            category = obj.optString("category", "Life"),
                            paperStyle = obj.optString("paperStyle", "cream"),
                            visibility = obj.optString("visibility", "PUBLIC"),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            isLiked = obj.optBoolean("isLiked", false),
                            isSaved = obj.optBoolean("isSaved", false),
                            viewCount = obj.optInt("viewCount", 1),
                            isReel = obj.optBoolean("isReel", false),
                            songTitle = obj.optString("songTitle", ""),
                            songArtist = obj.optString("songArtist", ""),
                            songUrl = obj.optString("songUrl", ""),
                            media = media
                        )
                    )
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveGuestPosts(posts: List<GuestLocalPost>) {
        val arr = JSONArray()
        posts.take(100).forEach { post ->
            val mediaArr = JSONArray()
            post.media.forEach { m ->
                mediaArr.put(JSONObject().apply {
                    put("id", m.id)
                    put("url", m.url)
                    put("isVideo", m.isVideo)
                })
            }
            arr.put(JSONObject().apply {
                put("id", post.id)
                put("title", post.title)
                put("content", post.content)
                put("category", post.category)
                put("paperStyle", post.paperStyle)
                put("visibility", post.visibility)
                put("createdAt", post.createdAt)
                put("isLiked", post.isLiked)
                put("isSaved", post.isSaved)
                put("viewCount", post.viewCount)
                put("isReel", post.isReel)
                put("songTitle", post.songTitle)
                put("songArtist", post.songArtist)
                put("songUrl", post.songUrl)
                put("media", mediaArr)
            })
        }
        prefs.edit().putString(KEY_GUEST_POSTS, arr.toString()).apply()
    }

    fun getGuestStories(): List<GuestLocalStory> {
        val raw = prefs.getString(KEY_GUEST_STORIES, null) ?: return emptyList()
        val now = System.currentTimeMillis()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val expiresAt = obj.optLong("expiresAt", 0L)
                    if (expiresAt > now) {
                        add(
                            GuestLocalStory(
                                id = obj.optString("id", UUID.randomUUID().toString()),
                                mediaUrl = obj.optString("mediaUrl", ""),
                                isVideo = obj.optBoolean("isVideo", false),
                                caption = obj.optString("caption", ""),
                                songTitle = obj.optString("songTitle", ""),
                                songArtist = obj.optString("songArtist", ""),
                                songUrl = obj.optString("songUrl", ""),
                                createdAt = obj.optLong("createdAt", now),
                                expiresAt = expiresAt
                            )
                        )
                    }
                }
            }.sortedByDescending { it.createdAt }
        }.getOrDefault(emptyList())
    }

    fun saveGuestStories(stories: List<GuestLocalStory>) {
        val now = System.currentTimeMillis()
        val arr = JSONArray()
        stories.filter { it.expiresAt > now }.take(30).forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("mediaUrl", s.mediaUrl)
                put("isVideo", s.isVideo)
                put("caption", s.caption)
                put("songTitle", s.songTitle)
                put("songArtist", s.songArtist)
                put("songUrl", s.songUrl)
                put("createdAt", s.createdAt)
                put("expiresAt", s.expiresAt)
            })
        }
        prefs.edit().putString(KEY_GUEST_STORIES, arr.toString()).apply()
    }

    fun getGuestComments(postId: String): List<GuestLocalComment> {
        val raw = prefs.getString(KEY_GUEST_COMMENTS, null) ?: return emptyList()
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray(postId) ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        GuestLocalComment(
                            id = obj.optString("id"),
                            authorName = obj.optString("authorName", "Guest"),
                            authorHandle = obj.optString("authorHandle", "guest_user"),
                            body = obj.optString("body", ""),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addGuestComment(postId: String, authorName: String, authorHandle: String, body: String): List<GuestLocalComment> {
        val trimmed = body.trim()
        if (trimmed.isEmpty()) return getGuestComments(postId)
        val root = runCatching {
            JSONObject(prefs.getString(KEY_GUEST_COMMENTS, null) ?: "{}")
        }.getOrDefault(JSONObject())
        val updated = getGuestComments(postId) + GuestLocalComment(
            id = UUID.randomUUID().toString(),
            authorName = authorName,
            authorHandle = authorHandle,
            body = trimmed,
            createdAt = System.currentTimeMillis()
        )
        val arr = JSONArray()
        updated.forEach { c ->
            arr.put(JSONObject().apply {
                put("id", c.id)
                put("authorName", c.authorName)
                put("authorHandle", c.authorHandle)
                put("body", c.body)
                put("createdAt", c.createdAt)
            })
        }
        root.put(postId, arr)
        prefs.edit().putString(KEY_GUEST_COMMENTS, root.toString()).apply()
        return updated
    }

    private fun resolveAndPersistEffectiveNow(nowMs: Long): Long {
        val lastSeen = prefs.getLong(KEY_LAST_SEEN_AT, 0L)
        val effectiveNow = maxOf(nowMs, lastSeen)
        if (effectiveNow > lastSeen) {
            prefs.edit().putLong(KEY_LAST_SEEN_AT, effectiveNow).apply()
        }
        return effectiveNow
    }

    companion object {
        private const val PREFS_NAME = "social_world_guest_prefs"
        private const val KEY_STARTED_AT = "guest_trial_started_at_ms"
        private const val KEY_LAST_SEEN_AT = "guest_trial_last_seen_at_ms"
        private const val KEY_DRAFT_NOTES = "guest_draft_notes_json"
        private const val KEY_GUEST_PROFILE = "guest_profile_json"
        private const val KEY_GUEST_POSTS = "guest_posts_json"
        private const val KEY_GUEST_STORIES = "guest_stories_json"
        private const val KEY_GUEST_COMMENTS = "guest_comments_json"

        const val TRIAL_DAYS = 7
        const val HOUR_MS = 60L * 60L * 1000L
        const val DAY_MS = 24L * HOUR_MS
        const val TRIAL_DURATION_MS = TRIAL_DAYS * DAY_MS

        internal fun computeStatus(startedAtMs: Long, effectiveNowMs: Long): GuestTrialStatus {
            val elapsedMs = (effectiveNowMs - startedAtMs).coerceAtLeast(0L)
            val remainingMs = (TRIAL_DURATION_MS - elapsedMs).coerceAtLeast(0L)
            val isExpired = elapsedMs >= TRIAL_DURATION_MS
            val remainingDays = if (isExpired) {
                0
            } else {
                ceil(remainingMs.toDouble() / DAY_MS.toDouble()).toInt().coerceIn(1, TRIAL_DAYS)
            }
            val remainingHours = if (isExpired) {
                0
            } else {
                ceil(remainingMs.toDouble() / HOUR_MS.toDouble()).toInt().coerceIn(1, TRIAL_DAYS * 24)
            }
            val progressFraction = if (isExpired) {
                0f
            } else {
                (remainingMs.toFloat() / TRIAL_DURATION_MS.toFloat()).coerceIn(0f, 1f)
            }
            return GuestTrialStatus(
                startedAtMs = startedAtMs,
                remainingMs = remainingMs,
                isExpired = isExpired,
                remainingDays = remainingDays,
                remainingHours = remainingHours,
                progressFraction = progressFraction
            )
        }
    }
}

data class GuestProfileData(
    val displayName: String = "Guest User",
    val nickname: String = "",
    val handle: String = "guest_user",
    val bio: String = "",
    val city: String = "Munshiganj",
    val avatarColorHex: String = "#1E3A5F",
    val avatarUri: String = ""
)

data class GuestLocalMedia(
    val id: String,
    val url: String,
    val isVideo: Boolean
)

data class GuestLocalPost(
    val id: String,
    val title: String,
    val content: String,
    val category: String,
    val paperStyle: String,
    val visibility: String,
    val createdAt: Long,
    val isLiked: Boolean,
    val isSaved: Boolean,
    val viewCount: Int,
    val isReel: Boolean,
    val songTitle: String,
    val songArtist: String,
    val songUrl: String,
    val media: List<GuestLocalMedia>
)

data class GuestLocalStory(
    val id: String,
    val mediaUrl: String,
    val isVideo: Boolean,
    val caption: String,
    val songTitle: String,
    val songArtist: String,
    val songUrl: String,
    val createdAt: Long,
    val expiresAt: Long
)

data class GuestLocalComment(
    val id: String,
    val authorName: String,
    val authorHandle: String,
    val body: String,
    val createdAt: Long
)
