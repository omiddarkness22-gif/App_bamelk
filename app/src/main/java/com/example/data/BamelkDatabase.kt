package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserEntity::class,
        PropertyEntity::class,
        BuyerEntity::class,
        AppointmentEntity::class,
        ChatMessageEntity::class,
        BuyerPrivateNoteEntity::class,
        NotificationEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class BamelkDatabase : RoomDatabase() {
    abstract fun dao(): BamelkDao

    companion object {
        @Volatile
        private var INSTANCE: BamelkDatabase? = null

        fun getInstance(context: Context): BamelkDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    BamelkDatabase::class.java,
                    "bamelk_database"
                ).build()
                INSTANCE = instance
                instance
            }
        }
    }
}
