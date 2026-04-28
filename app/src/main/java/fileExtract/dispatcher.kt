package fileExtract

import java.io.File

class FileExtractorDispatcher(
    private val extractors: List<FileDocumentExtractor>
) {

    suspend fun dispatch(
        file: File,
        mimeType: String,
        extension: String
    ): ExtractedDocument {

        val extractor = extractors.firstOrNull {
            it.canHandle(mimeType, extension)
        } ?: throw UnsupportedOperationException(
            "Unsupported file type: $mimeType ($extension)"
        )

        return extractor.extract(file, mimeType)
    }
}
