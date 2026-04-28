package docModels

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fileExtract.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import llm.buildPrompt
import roomStuff.*
import vectorDatabase.*
import java.io.File
import javax.inject.Inject

@HiltViewModel
class PdfViewModel @Inject constructor(
    private val dao: DocumentDao
) : ViewModel() {

    sealed class EmbeddingState {
        object Idle : EmbeddingState()
        object Loading : EmbeddingState()
        object Success : EmbeddingState()
        data class Error(val message: String) : EmbeddingState()
    }
    private val _embeddingState = MutableStateFlow<EmbeddingState>(EmbeddingState.Idle)
    val embeddingState: StateFlow<EmbeddingState> = _embeddingState

    companion object {
        private const val BATCH_SIZE = 10
        private const val TAG = "PdfViewModel"
    }

    // ═══════════════════════════════════════════════════════════════
    // INITIALIZATION - Initialize llama.cpp backend once
    // ═══════════════════════════════════════════════════════════════
    init {
        // Move off main thread - OpenCL kernel compilation blocks for several seconds
        viewModelScope.launch(Dispatchers.IO) {
            try {
                LlamaBridge.initBackend()
                Log.d(TAG, "✓ llama.cpp backend initialized")
            } catch (e: Exception) {
                Log.e(TAG, "✗ Failed to init backend", e)
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // DOCUMENT MANAGEMENT
    // ═══════════════════════════════════════════════════════════════
    fun handleDocument(uri: Uri, context: Context) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = copyFileToInternalStorage(context, uri)
            val mimeType = getMimeType(context, uri)

            val document = DocumentEntity(
                fileName = file.name,
                filePath = file.absolutePath,
                fileSize = file.length(),
                mimeType = mimeType,
                extension = getExtension(file.name)
            )

            dao.insertDocument(document)
        }
    }

    fun deleteDocument(doc: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            dao.deleteDocument(doc)
            File(doc.filePath).delete()
        }
    }

    val documents = dao.getAllDocuments()
        .stateIn(viewModelScope, SharingStarted.Lazily, emptyList())

    // ═══════════════════════════════════════════════════════════════
    // DOCUMENT EXTRACTION
    // ═══════════════════════════════════════════════════════════════
    private val extractorEngine = InternalFileTextExtractionEngine(
        dispatcher = FileExtractorDispatcher(
            listOf(
                PlainTextFileExtractor(),
                PdfTextFileExtractor(),
                DocxFileExtractor(),
                XlsxFileExtractor(),
                ImageOcrFileExtractor(),
                UnsupportedFileExtractor()
            )
        )
    )

    private val _extractedDoc = MutableStateFlow<ExtractedDocument?>(null)
    val extractedDoc = _extractedDoc.asStateFlow()

    fun extractDocument(document: DocumentEntity) {
        viewModelScope.launch(Dispatchers.IO) {
            _extractedDoc.value = extractorEngine.extract(document)
        }
    }

    fun clearPreview() {
        _extractedDoc.value = null
    }

    // ═══════════════════════════════════════════════════════════════
    // DOCUMENT SELECTION
    // ═══════════════════════════════════════════════════════════════
    private val _selectedDocs = MutableStateFlow<Set<Long>>(emptySet())
    val selectedDocs = _selectedDocs.asStateFlow()

    fun toggleSelection(id: Long) {
        _selectedDocs.value =
            if (_selectedDocs.value.contains(id)) _selectedDocs.value - id
            else _selectedDocs.value + id
    }

    fun clearSelection() {
        _selectedDocs.value = emptySet()
    }

    // ═══════════════════════════════════════════════════════════════
    // COMBINED DOCUMENT EXTRACTION
    // ═══════════════════════════════════════════════════════════════
    private val _combinedText = MutableStateFlow<String?>(null)
    val combinedText = _combinedText.asStateFlow()

    private val _navigateToCombined = MutableStateFlow(false)
    val navigateToCombined = _navigateToCombined.asStateFlow()

    fun extractMultipleDocuments() {
        viewModelScope.launch(Dispatchers.IO) {
            val selected = documents.value.filter { _selectedDocs.value.contains(it.id) }
            val builder = StringBuilder()

            val results = selected.map { async { it to extractorEngine.extract(it) } }.awaitAll()

            results.forEach { (doc, res) ->
                builder.append("\n\n---- ${doc.fileName} ----\n\n")
                builder.append(res.textBlocks.joinToString("\n") { it.text })
            }

            withContext(Dispatchers.Main) {
                _combinedText.value = builder.toString()
                clearSelection()
                _navigateToCombined.value = true
            }
        }
    }

    fun onNavigatedToCombined() {
        _navigateToCombined.value = false
    }

    // ═══════════════════════════════════════════════════════════════
    // EMBEDDING MODEL - Real llama.cpp implementation
    // ═══════════════════════════════════════════════════════════════
    private val _embeddingModelLoaded = MutableStateFlow(false)
    val embeddingModelLoaded = _embeddingModelLoaded.asStateFlow()

    val embeddedChunks = MutableStateFlow<List<DocumentChunk>>(emptyList())

    private val _embeddingProgress = MutableStateFlow("")
    val embeddingProgress = _embeddingProgress.asStateFlow()

    /**
     * Load embedding model from storage
     * @param context Application context
     * @param modelName Model filename (e.g., "nomic-embed-text-v1.5.Q4_K_M.gguf")
     * @param nGpuLayers Number of GPU layers (default 99 = all)
     */

    suspend fun loadEmbeddingModel(
        context: Context,
        modelName: String = "nomic.gguf",
        nGpuLayers: Int = 20
    ): Boolean = withContext(Dispatchers.IO) {
        if (_embeddingModelLoaded.value) return@withContext true
        try {
            Log.d(TAG, "Loading embedding model: $modelName")
            _embeddingProgress.value = "Loading model..."

            val modelFile = copyModel(context, modelName)

            if (!modelFile.exists()) {
                Log.e(TAG, "Model file not found: ${modelFile.absolutePath}")
                _embeddingProgress.value = "Error: Model file not found"
                return@withContext false
            }

            Log.d(TAG, "Model path: ${modelFile.absolutePath}")


            val success = LlamaBridge.loadEmbeddingModel(
                path = modelFile.absolutePath,
                nGpuLayers = nGpuLayers
            )

            if (success) {
                _embeddingModelLoaded.value = true
                _embeddingProgress.value = "Model loaded"
                Log.d(TAG, "✓ Embedding model loaded successfully")
            } else {
                _embeddingProgress.value = "Error: Failed to load model"
                Log.e(TAG, "✗ Failed to load embedding model")
            }

            success
        } catch (e: Exception) {
            Log.e(TAG, "Error loading embedding model", e)
            _embeddingProgress.value = "Error: ${e.message}"
            false
        }
    }

    /**
     * Create embeddings for text using real llama.cpp
     * @param context Application context
     * @param text Text to embed (will be chunked automatically)
     */
    fun createEmbeddings(context: Context, text: String) {

        if (_embeddingState.value is EmbeddingState.Loading) {
            Log.w(TAG, "Embedding already running, skipping")
            return
        }

        viewModelScope.launch(Dispatchers.IO) {
            try {
                _embeddingState.value = EmbeddingState.Loading   // ✅ ADD THIS

                Log.d(TAG, "Starting embedding pipeline")
                _embeddingProgress.value = "Starting..."

                // Load model if not loaded
                if (!_embeddingModelLoaded.value) {
                    Log.d(TAG, "Loading embedding model first...")
                    val loaded = loadEmbeddingModel(context)
                    if (!loaded) {
                        _embeddingProgress.value = "Error: Failed to load model"
                        Log.e(TAG, "Cannot create embeddings - model not loaded")
                        return@launch
                    }
                }

                // Chunk the text
                Log.d(TAG, "Chunking text...")
                _embeddingProgress.value = "Chunking text..."
                val chunks = chunkText(text)
                Log.d(TAG, "Created ${chunks.size} chunks")

                val database = mutableListOf<DocumentChunk>()

                // Process chunks in batches
                chunks.chunked(BATCH_SIZE).forEachIndexed { batchIndex, batch ->
                    val batchNum = batchIndex + 1
                    val totalBatches = (chunks.size + BATCH_SIZE - 1) / BATCH_SIZE

                    Log.d(TAG, "Processing batch $batchNum/$totalBatches")
                    _embeddingProgress.value = "Embedding batch $batchNum/$totalBatches"

                    // Process batch items in parallel
                    // REPLACE the parallel batch processing block with this:
                    val batchResults = batch.mapIndexed { indexInBatch, chunk ->
                        val globalIndex = batchIndex * BATCH_SIZE + indexInBatch
                        val embedding = LlamaBridge.embedTextSafe(chunk)  // sequential, no async
                        if (embedding == null) {
                            Log.e(TAG, "Failed to embed chunk $globalIndex")
                            null
                        } else {
                            Log.d(TAG, "✓ Chunk $globalIndex: ${embedding.size} dims")
                            DocumentChunk(chunk, embedding)
                        }
                    }

                    // Add successful embeddings
                    batchResults.filterNotNull().forEach { database.add(it) }

                    // Yield to keep UI responsive
                    yield()
                }

                Log.d(TAG, "✓ Embedding complete: ${database.size} chunks")
                _embeddingProgress.value = "Complete: ${database.size} chunks"

                // Store in ViewModel
                embeddedChunks.value = database

            } catch (e: Exception) {
                Log.e(TAG, "Error in embedding pipeline", e)
                _embeddingProgress.value = "Error: ${e.message}"
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // LLM MODEL - Real llama.cpp implementation
    // ═══════════════════════════════════════════════════════════════
    private val _llmModelLoaded = MutableStateFlow(false)
    val llmModelLoaded = _llmModelLoaded.asStateFlow()

    // For backwards compatibility
    val modelLoaded: StateFlow<Boolean> = _llmModelLoaded

    private val _answer = MutableStateFlow("")
    val answer: StateFlow<String> = _answer

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    /**
     * Load LLM model from storage
     * @param context Application context
     * @param modelName Model filename (e.g., "qwen2.5-1.5b-instruct-q4_k_m.gguf")
     * @param nCtx Context size (default 2048)
     * @param nGpuLayers Number of GPU layers (default 99 = all)
     */
    suspend fun loadLLMModel(
        context: Context,
        modelName: String = "qwen.gguf",
        nCtx: Int = 2048,
        nGpuLayers: Int = 20
    ): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.d(TAG, "Loading LLM model: $modelName")

            val modelFile = copyModel(context, modelName)
            Log.d(TAG, "Model file size: ${modelFile.length()} bytes") // should be ~1GB+
            if (modelFile.length() < 1_000_000) {
                Log.e(TAG, "Model file is too small - copy failed!")
                return@withContext false
            }

            if (!modelFile.exists()) {
                Log.e(TAG, "Model file not found: ${modelFile.absolutePath}")
                return@withContext false
            }

            Log.d(TAG, "Model path: ${modelFile.absolutePath}")

            val success = LlamaBridge.loadLLMModel(
                path = modelFile.absolutePath,
                nCtx = nCtx,
                nGpuLayers = nGpuLayers
            )

            if (success) {
                _llmModelLoaded.value = true
                Log.d(TAG, "✓ LLM model loaded successfully")
            } else {
                Log.e(TAG, "✗ Failed to load LLM model")
            }

            success
        } catch (e: Exception) {
            Log.e(TAG, "Error loading LLM model", e)
            false
        }
    }

    /**
     * Legacy function for backwards compatibility
     */
    fun loadModel(path: String, useGpu: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            val file = File(path)
            if (file.exists()) {
                val success = LlamaBridge.loadLLMModel(
                    path = path,
                    nCtx = 2048,
                    nGpuLayers = if (useGpu) 99 else 0
                )
                _llmModelLoaded.value = success
            } else {
                Log.e(TAG, "Model file not found: $path")
            }
        }
    }

    /**
     * Legacy function for backwards compatibility
     */
    fun loadTinyLlama(context: Context, useGpu: Boolean = true) {
        viewModelScope.launch(Dispatchers.IO) {
            loadLLMModel(
                context = context,
                modelName = "qwen.gguf",
                nCtx = 2048,
                nGpuLayers = if (useGpu) 99 else 0
            )
        }
    }

    /**
     * Answer question using RAG pipeline (Retrieval Augmented Generation)
     * @param question User's question
     * @return Generated answer
     */
    suspend fun askQuestion(question: String): String = withContext(Dispatchers.IO) {
        try {
            val database = embeddedChunks.value

            if (database.isEmpty()) {
                return@withContext "Error: No documents embedded yet. Please create embeddings first."
            }

            // 1. Load embedding model if needed
            if (!_embeddingModelLoaded.value) {
                return@withContext "Error: Embedding model not loaded"
            }

            Log.d(TAG, "Embedding question: $question")

            // 2. Embed the question
            val questionEmbedding = LlamaBridge.embedTextSafe(question)
            if (questionEmbedding == null) {
                return@withContext "Error: Failed to embed question"
            }

            Log.d(TAG, "Question embedded (${questionEmbedding.size} dims)")

            // 3. Search for relevant chunks
            val topChunks = searchChunks(questionEmbedding, database, topK = 5)
            val context = topChunks.joinToString("\n\n") { it.text }

            Log.d(TAG, "Found ${topChunks.size} relevant chunks")
            Log.d(TAG, "Context: ${context.take(200)}...")

            // 4. Load LLM if needed
            if (!_llmModelLoaded.value) {
                return@withContext "Error: LLM model not loaded. Please load a model first."
            }

            // 5. Build prompt
            val prompt = buildPrompt(topChunks, question)
            Log.d(TAG, "Generated prompt: ${prompt.take(200)}...")

            // 6. Generate answer using llama.cpp
            Log.d(TAG, "Generating answer...")
            val answer = LlamaBridge.generate(
                prompt = prompt,
                maxTokens = 512,
                temperature = 0.7f,
                topP = 0.9f
            )

            Log.d(TAG, "✓ Generated answer: ${answer.length} chars")
            answer

        } catch (e: Exception) {
            Log.e(TAG, "Error in askQuestion", e)
            "Error: ${e.message}"
        }
    }

    /**
     * Handle question from UI
     */
    fun onAskQuestion(question: String) {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _answer.value = askQuestion(question)
            } catch (e: Exception) {
                _answer.value = "Error: ${e.message}"
                Log.e(TAG, "Error answering question", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    // ═══════════════════════════════════════════════════════════════
    // CLEANUP
    // ═══════════════════════════════════════════════════════════════
    override fun onCleared() {
        super.onCleared()

        // Free all llama.cpp resources
        try {
            LlamaBridge.freeAll()
            Log.d(TAG, "✓ All models freed")
        } catch (e: Exception) {
            Log.e(TAG, "Error freeing models", e)
        }

        // Clear embeddings
        embeddedChunks.value = emptyList()
    }
}

