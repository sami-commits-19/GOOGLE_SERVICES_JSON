package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.CommentEntity
import com.example.data.model.FriendshipEntity
import com.example.data.model.MessageEntity
import com.example.data.model.NoteEntity
import com.example.data.model.UserProfileEntity

@Database(
    entities = [
        UserProfileEntity::class,
        NoteEntity::class,
        CommentEntity::class,
        FriendshipEntity::class,
        MessageEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class NoteCircleDatabase : RoomDatabase() {
    abstract fun dao(): NoteCircleDao

    companion object {
        @Volatile
        private var INSTANCE: NoteCircleDatabase? = null

        fun getInstance(context: Context): NoteCircleDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NoteCircleDatabase::class.java,
                    "notecircle_local.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also { INSTANCE = it }
            }
        }
    }
}
