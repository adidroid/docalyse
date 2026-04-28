package fileExtract

import java.io.File

class UnsupportedFileExtractor : FileDocumentExtractor {

    override fun canHandle(mimeType: String, extension: String) = true

    override suspend fun extract(
        file: File,
        mimeType: String
    ): ExtractedDocument {
        return ExtractedDocument(
            sourceUri = file.toURI(),
            mimeType = mimeType,
            textBlocks = emptyList(),
            warnings = listOf("This file type is not supported for text extraction")
        )
    }
}
sealed class ExtractionResult {
    data class Success(val document: ExtractedDocument) : ExtractionResult()
    data class Failure(val warnings: List<String>) : ExtractionResult()
}
