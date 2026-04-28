package fileExtract

import java.net.URI

data class ExtractedDocument(
    val sourceUri: URI,
    val mimeType: String,
    val textBlocks: List<TextBlock>,
    val tables: List<String> = emptyList(),
    val metadata: DocumentMetadata = DocumentMetadata(),
    val warnings: List<String> = emptyList()
)

data class TextBlock(
    val text: String,
    val page: Int? = null,
    val confidence: Float? = null
)

data class TableBlock(
    val rows: List<List<String>>,
    val page: Int? = null
)

data class DocumentMetadata(
    val title: String? = null,
    val author: String? = null,
    val pageCount: Int? = null
)
