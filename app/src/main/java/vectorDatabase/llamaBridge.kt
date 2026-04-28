package vectorDatabase


import android.util.Log
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object LlamaBridge {

    private const val TAG = "LlamaBridge"

    init {
        try {
            System.loadLibrary("test_native")
            Log.d(TAG, "✓ Native library loaded successfully")
        } catch (e: UnsatisfiedLinkError) {
            Log.e(TAG, "✗ Failed to load native library", e)
            throw e
        }
    }

    external fun initBackend()

    external fun loadEmbeddingModel(path: String, nGpuLayers: Int = 20): Boolean

    external fun embedText(text: String): FloatArray?
    private val mutex = Mutex()

    suspend fun embedTextSafe(text: String): FloatArray? {
        return mutex.withLock {
            embedText(text)
        }
    }


    external fun freeEmbeddingModel()

    external fun loadLLMModel(
        path: String,
        nCtx: Int = 2048,
        nGpuLayers: Int = 20
    ): Boolean

    external fun generate(
        prompt: String,
        maxTokens: Int = 512,
        temperature: Float = 0.7f,
        topP: Float = 0.9f
    ): String

    external fun freeLLMModel()

    external fun freeAll()

    external fun getModelInfo(): String
}