package roomStuff

import android.content.Context
import android.net.Uri
import androidx.compose.ui.text.toLowerCase
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "document_table")
data class DocumentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    val fileName: String,
    val filePath: String,
    val fileSize: Long,
    val mimeType: String,
    val extension: String,
    val addedAt: Long = System.currentTimeMillis()
)

fun getMimeType(context: Context, uri: Uri): String {
    return context.contentResolver.getType(uri) ?: "application/octet-stream"
}

fun getExtension(fileName: String): String {
    return fileName.substringAfterLast('.', "").lowercase()
}



