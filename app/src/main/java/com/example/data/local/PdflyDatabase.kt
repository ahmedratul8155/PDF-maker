package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [DocumentEntity::class, FolderEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PdflyDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun folderDao(): FolderDao

    companion object {
        @Volatile
        private var INSTANCE: PdflyDatabase? = null

        fun getInstance(context: Context): PdflyDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PdflyDatabase::class.java,
                    "pdfly_vault.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
