package docModels

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import android.content.ContentResolver
import android.provider.OpenableColumns

fun copyFileToInternalStorage(context: Context, uri: Uri): File {
    val resolver = context.contentResolver

    val fileName = queryFileName(resolver, uri)
        ?: "doc_${System.currentTimeMillis()}"

    val file = File(context.filesDir, fileName)

    resolver.openInputStream(uri)?.use { input ->
        FileOutputStream(file).use { output ->
            input.copyTo(output)
        }
    }

    return file
}



fun queryFileName(
    resolver: ContentResolver,
    uri: Uri
): String? {
    val cursor = resolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null
    )

    cursor?.use {
        if (it.moveToFirst()) {
            return it.getString(
                it.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME)
            )
        }
    }
    return null
}

