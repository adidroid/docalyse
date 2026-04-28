package docModels

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

fun openDocument(context: Context, filePath: String, mimeType: String) {
    val file = File(filePath)

    val uri = FileProvider.getUriForFile(
        context,
        "${context.packageName}.provider",
        file
    )

    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }

    context.startActivity(intent)
}


