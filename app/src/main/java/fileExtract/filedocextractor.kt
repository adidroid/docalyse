package fileExtract

import java.io.File

interface FileDocumentExtractor {

    fun canHandle(
        mimeType: String,
        extension: String
    ): Boolean

    suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument
}
