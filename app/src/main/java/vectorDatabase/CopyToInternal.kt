package vectorDatabase

import android.content.Context
import java.io.File

fun copyModel(context: Context, name: String): File {
    val outFile = File(context.filesDir, name)

    if (!outFile.exists()) {
        context.assets.open("models/$name").use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output)
            }
        }
    }

    return outFile
}

