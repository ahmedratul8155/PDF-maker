package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val filePath: String,
    val thumbnailPath: String? = null,
    val folderName: String = "General",
    val pageCount: Int = 1,
    val sizeBytes: Long = 0L,
    val isFavorite: Boolean = false,
    val isPasswordProtected: Boolean = false,
    val sourceType: String = "SCAN",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val name: String,
    val accentHex: Long = 0xFF7C3AED,
    val createdAt: Long = System.currentTimeMillis()
)
