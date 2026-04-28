package fileExtract

import android.util.Log
import roomStuff.DocumentEntity
import java.io.File

class InternalFileTextExtractionEngine(
    private val dispatcher: FileExtractorDispatcher
) {

    suspend fun extract(
        document: DocumentEntity
    ): ExtractedDocument {
        Log.d("Extractor", "Starting extraction for ${document.fileName}")

        val file = File(document.filePath)

        Log.d("Extractor", "File exists = ${file.exists()}")

        if (!file.exists()) {
            throw IllegalStateException("File does not exist: ${document.filePath}")
        }

        return dispatcher.dispatch(
            file = file,
            mimeType = document.mimeType,
            extension = document.extension
        )
    }
}
