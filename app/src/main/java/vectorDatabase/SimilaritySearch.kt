package vectorDatabase

import kotlin.math.sqrt

fun searchChunks(
    queryEmbedding: FloatArray,
    database: List<DocumentChunk>,
    topK: Int
): List<DocumentChunk> {

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {

        var dot = 0f
        var normA = 0f
        var normB = 0f

        for (i in a.indices) {
            dot += a[i] * b[i]
            normA += a[i] * a[i]
            normB += b[i] * b[i]
        }

        return dot / (kotlin.math.sqrt(normA) * kotlin.math.sqrt(normB))
    }

    return database
        .map { chunk ->
            Pair(chunk, cosineSimilarity(queryEmbedding, chunk.embedding))
        }
        .sortedByDescending { it.second }
        .take(topK)
        .map { it.first }
}