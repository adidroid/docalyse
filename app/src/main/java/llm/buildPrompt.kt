package llm

import vectorDatabase.DocumentChunk


fun buildPrompt(chunks: List<DocumentChunk>, question: String): String {
    val context = chunks.joinToString("\n\n") { it.text }

    return "<|system|>\nUse the context below to answer the question. Be concise.\n\nContext:\n$context</s>\n<|user|>\n$question</s>\n<|assistant|>\n"
}