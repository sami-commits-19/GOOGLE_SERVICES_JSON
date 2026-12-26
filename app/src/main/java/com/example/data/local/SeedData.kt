package com.example.data.local

import com.example.data.model.CommentEntity
import com.example.data.model.FriendshipEntity
import com.example.data.model.FriendshipStatus
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.NoteVisibility
import com.example.data.model.UserProfileEntity

object SeedData {
    private val now = System.currentTimeMillis()
    private const val MIN = 60_000L
    private const val HOUR = 3_600_000L
    private const val DAY = 86_400_000L

    val communityUsers = listOf(
        UserProfileEntity(
            uid = "user_nabila",
            handle = "nabila_writes",
            displayName = "Nabila Rahman",
            bio = "Collecting tiny afternoon stories, rooftop tea moments, and poems from Dhaka.",
            avatarColorHex = "#D96240",
            isCurrentUser = false,
            joinedAt = now - 42 * DAY
        ),
        UserProfileEntity(
            uid = "user_tanvir",
            handle = "tanvir_ink",
            displayName = "Tanvir Hasan",
            bio = "Product designer & late-night thinker. Writing about simple living and craft.",
            avatarColorHex = "#1E3A5F",
            isCurrentUser = false,
            joinedAt = now - 35 * DAY
        ),
        UserProfileEntity(
            uid = "user_farhana",
            handle = "farhana_diary",
            displayName = "Farhana Islam",
            bio = "Book lover, plant mom, sharing daily journal lines and reading notes.",
            avatarColorHex = "#2F7D6D",
            isCurrentUser = false,
            joinedAt = now - 28 * DAY
        ),
        UserProfileEntity(
            uid = "user_shakil",
            handle = "shakil_notes",
            displayName = "Shakil Karim",
            bio = "Chasing sunsets, sketching ideas, and saving quotes worth remembering.",
            avatarColorHex = "#B87D28",
            isCurrentUser = false,
            joinedAt = now - 19 * DAY
        ),
        UserProfileEntity(
            uid = "user_mehzabin",
            handle = "mehzabin_k",
            displayName = "Mehzabin Chowdhury",
            bio = "Architecture student keeping a notebook of quiet corners and rainy streets.",
            avatarColorHex = "#8C4A6B",
            isCurrentUser = false,
            joinedAt = now - 12 * DAY
        )
    )

    val starterNotes = listOf(
        NoteEntity(
            id = "note_1",
            authorId = "user_nabila",
            authorName = "Nabila Rahman",
            authorHandle = "nabila_writes",
            authorAvatarColor = "#D96240",
            title = "Rainy Evening Tea & Unfinished Books",
            content = "Brishtir dine janala khule ek cup cha nie boshe thaka alada ek shanti. Ajke purono ekta diary khule dekhlam — du bochor age ja likhechilam, aaj sob kichu onek halka ar shundor mone hocche.\n\nWrite down small moments today; future you will smile reading them.",
            category = "Diary",
            paperStyle = "honey",
            visibility = NoteVisibility.PUBLIC.name,
            likesCount = 14,
            isLikedByMe = false,
            commentsCount = 2,
            isBookmarked = false,
            createdAt = now - 48 * MIN
        ),
        NoteEntity(
            id = "note_2",
            authorId = "user_tanvir",
            authorName = "Tanvir Hasan",
            authorHandle = "tanvir_ink",
            authorAvatarColor = "#1E3A5F",
            title = "3 Rules I Use to Keep My Mind Calm",
            content = "1. Don't answer messages like it's an emergency unless it truly is.\n2. Write one honest paragraph every morning before opening any feed.\n3. Spend time with people whose silence feels comfortable.\n\nSimple habits beat loud plans every single time.",
            category = "Thought",
            paperStyle = "sky",
            visibility = NoteVisibility.PUBLIC.name,
            likesCount = 27,
            isLikedByMe = false,
            commentsCount = 1,
            isBookmarked = true,
            createdAt = now - 3 * HOUR
        ),
        NoteEntity(
            id = "note_3",
            authorId = "user_farhana",
            authorName = "Farhana Islam",
            authorHandle = "farhana_diary",
            authorAvatarColor = "#2F7D6D",
            title = "Chotto Ekta Kobita",
            content = "Akasher kone jome thaka megh,\nBatashe mishe thaka bheja matir gondho.\nKothao kono tara nei aaj,\nTobuo mone ek odbhut alo.",
            category = "Poem",
            paperStyle = "sage",
            visibility = NoteVisibility.FRIENDS_ONLY.name,
            likesCount = 19,
            isLikedByMe = false,
            commentsCount = 1,
            isBookmarked = false,
            createdAt = now - 7 * HOUR
        ),
        NoteEntity(
            id = "note_4",
            authorId = "user_shakil",
            authorName = "Shakil Karim",
            authorHandle = "shakil_notes",
            authorAvatarColor = "#B87D28",
            title = "Weekend Sketchbook Idea",
            content = "What if we start a small Sunday thread where everyone shares just ONE line they learned this week? No long essays, just real human takeaways.",
            category = "Idea",
            paperStyle = "clay",
            visibility = NoteVisibility.PUBLIC.name,
            likesCount = 11,
            isLikedByMe = false,
            commentsCount = 0,
            isBookmarked = false,
            createdAt = now - 1 * DAY
        ),
        NoteEntity(
            id = "note_5",
            authorId = "user_mehzabin",
            authorName = "Mehzabin Chowdhury",
            authorHandle = "mehzabin_k",
            authorAvatarColor = "#8C4A6B",
            title = "A Quote That Stuck With Me",
            content = "\"Attention is the rarest and purest form of generosity.\"\n\nSometimes the best gift we can give a friend is simply reading their words slowly and actually replying.",
            category = "Quote",
            paperStyle = "cream",
            visibility = NoteVisibility.PUBLIC.name,
            likesCount = 34,
            isLikedByMe = false,
            commentsCount = 1,
            isBookmarked = false,
            createdAt = now - 2 * DAY
        )
    )

    val starterComments = listOf(
        CommentEntity(
            id = "cmt_1",
            noteId = "note_1",
            authorId = "user_farhana",
            authorName = "Farhana Islam",
            authorHandle = "farhana_diary",
            authorAvatarColor = "#2F7D6D",
            body = "Eta pore khub bhalo laglo! Old diaries really feel like time capsules.",
            createdAt = now - 32 * MIN
        ),
        CommentEntity(
            id = "cmt_2",
            noteId = "note_1",
            authorId = "user_tanvir",
            authorName = "Tanvir Hasan",
            authorHandle = "tanvir_ink",
            authorAvatarColor = "#1E3A5F",
            body = "Rain + warm tea is genuinely unbeatable.",
            createdAt = now - 18 * MIN
        ),
        CommentEntity(
            id = "cmt_3",
            noteId = "note_2",
            authorId = "user_nabila",
            authorName = "Nabila Rahman",
            authorHandle = "nabila_writes",
            authorAvatarColor = "#D96240",
            body = "Rule #2 changed my mornings completely. Thank you for sharing!",
            createdAt = now - 2 * HOUR
        ),
        CommentEntity(
            id = "cmt_4",
            noteId = "note_3",
            authorId = "user_mehzabin",
            authorName = "Mehzabin Chowdhury",
            authorHandle = "mehzabin_k",
            authorAvatarColor = "#8C4A6B",
            body = "Khub shundor hoyeche, Farhana!",
            createdAt = now - 5 * HOUR
        ),
        CommentEntity(
            id = "cmt_5",
            noteId = "note_5",
            authorId = "user_shakil",
            authorName = "Shakil Karim",
            authorHandle = "shakil_notes",
            authorAvatarColor = "#B87D28",
            body = "Bookmarking this one immediately.",
            createdAt = now - 36 * HOUR
        )
    )

    val starterFriendships = listOf(
        FriendshipEntity(
            id = "fr_nabila",
            otherUserId = "user_nabila",
            status = FriendshipStatus.FRIEND.name,
            updatedAt = now - 10 * DAY
        ),
        FriendshipEntity(
            id = "fr_farhana",
            otherUserId = "user_farhana",
            status = FriendshipStatus.FRIEND.name,
            updatedAt = now - 6 * DAY
        ),
        FriendshipEntity(
            id = "fr_tanvir",
            otherUserId = "user_tanvir",
            status = FriendshipStatus.REQUEST_RECEIVED.name,
            updatedAt = now - 2 * HOUR
        )
    )

    fun starterMessagesFor(currentUserId: String): List<MessageEntity> {
        val convNabila = conversationIdFor(currentUserId, "user_nabila")
        val convFarhana = conversationIdFor(currentUserId, "user_farhana")
        return listOf(
            MessageEntity(
                id = "msg_1",
                conversationId = convNabila,
                senderId = "user_nabila",
                recipientId = currentUserId,
                body = "Hey! Welcome to NoteCircle. Excited to read your notes here!",
                sentAt = now - 42 * MIN,
                isRead = false
            ),
            MessageEntity(
                id = "msg_2",
                conversationId = convNabila,
                senderId = "user_nabila",
                recipientId = currentUserId,
                body = "Which paper mood is your favorite? Mine is Honey for rainy day notes.",
                sentAt = now - 40 * MIN,
                isRead = false
            ),
            MessageEntity(
                id = "msg_3",
                conversationId = convFarhana,
                senderId = "user_farhana",
                recipientId = currentUserId,
                body = "Salam! Feel free to drop a note anytime — always happy to chat.",
                sentAt = now - 5 * HOUR,
                isRead = true
            )
        )
    }

    fun conversationIdFor(uidA: String, uidB: String): String {
        return if (uidA < uidB) "${uidA}__${uidB}" else "${uidB}__${uidA}"
    }
}
