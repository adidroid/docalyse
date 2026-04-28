package vectorDatabase

fun chunkText(text: String, chunkSize: Int = 300, overlap: Int = 50): List<String> {
    // Split on sentence boundaries first
    val sentences = text.replace("\n", " ")
        .split(Regex("(?<=[.!?])\\s+"))
        .filter { it.isNotBlank() }

    val chunks = mutableListOf<String>()
    var current = StringBuilder()

    for (sentence in sentences) {
        if (current.length + sentence.length > chunkSize && current.isNotEmpty()) {
            chunks.add(current.toString().trim())
            // Keep last `overlap` chars for context continuity
            val overlapText = current.takeLast(overlap)
            current = StringBuilder(overlapText)
        }
        current.append(" ").append(sentence)
    }
    if (current.isNotEmpty()) chunks.add(current.toString().trim())

    return chunks
}