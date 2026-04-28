package vectorDatabase

data class DocumentChunk(
    val text: String,
    val embedding: FloatArray
)

//for the data that is getting chunked ofc nigga
