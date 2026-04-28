package fileExtract

import android.util.Log
import java.io.File

class PlainTextFileExtractor : FileDocumentExtractor {

    override fun canHandle(
        mimeType: String,
        extension: String
    ): Boolean {
        return mimeType.startsWith("text/") ||
                extension in listOf("txt", "md", "log")
    }

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {

        Log.d("PlainTextExtractor", "Reading file: ${file.absolutePath}")
        Log.d("PlainTextExtractor", "Size: ${file.length()}")

        val text = file.readText(Charsets.UTF_8)

        Log.d("PlainTextExtractor", "Read ${text.length} chars")

        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = listOf(TextBlock(text = text))
        )
    }

}
