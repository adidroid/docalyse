#include <jni.h>
#include <string>
#include <vector>
#include <thread>
#include <android/log.h>
#include "llama.h"

#define LOG_TAG "LLAMA_NATIVE"
#define LOGD(...) __android_log_print(ANDROID_LOG_DEBUG, LOG_TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, LOG_TAG, __VA_ARGS__)
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, LOG_TAG, __VA_ARGS__)

// ═══════════════════════════════════════════════════════════════
// GLOBAL STATE - Two separate models
// ═══════════════════════════════════════════════════════════════
static llama_model* embedding_model = nullptr;
static llama_context* embedding_ctx = nullptr;

static llama_model* llm_model = nullptr;
static llama_context* llm_ctx = nullptr;

static bool backend_initialized = false;

// ═══════════════════════════════════════════════════════════════
// BACKEND INITIALIZATION (Call once)
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT void JNICALL
Java_vectorDatabase_LlamaBridge_initBackend(JNIEnv* env, jobject) {
    if (backend_initialized) {
        LOGD("Backend already initialized");
        return;
    }

    llama_backend_init();
    backend_initialized = true;

    LOGI("llama.cpp backend initialized");
    LOGI("System info: %s", llama_print_system_info());
}

// ═══════════════════════════════════════════════════════════════
// EMBEDDING MODEL - Load and Initialize
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT jboolean JNICALL
Java_vectorDatabase_LlamaBridge_loadEmbeddingModel(
        JNIEnv* env,
        jobject,
        jstring path_,
        jint n_gpu_layers) {

    const char* path = env->GetStringUTFChars(path_, 0);
    LOGI("Loading embedding model: %s (GPU layers: %d)", path, n_gpu_layers);

    // Clean up existing model
    if (embedding_ctx) {
        llama_free(embedding_ctx);
        embedding_ctx = nullptr;
    }
    if (embedding_model) {
        llama_free_model(embedding_model);
        embedding_model = nullptr;
    }

    // Model parameters
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = n_gpu_layers;
    model_params.use_mmap = false;
    model_params.use_mlock = false;

    // Load model
    embedding_model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(path_, path);

    if (!embedding_model) {
        LOGE("Failed to load embedding model");
        return JNI_FALSE;
    }

    LOGI("Embedding model loaded successfully");

    // Context parameters for embeddings
    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = 512;
    ctx_params.n_batch = 512;
    ctx_params.n_ubatch = 512;
    ctx_params.embeddings = true;  // CRITICAL for embeddings
    ctx_params.n_threads = 2;
    ctx_params.offload_kqv = false;  // Not needed for embeddings

    // Create context
    embedding_ctx = llama_new_context_with_model(embedding_model, ctx_params);

    if (!embedding_ctx) {
        LOGE("Failed to create embedding context");
        llama_free_model(embedding_model);
        embedding_model = nullptr;
        return JNI_FALSE;
    }

    LOGI("Embedding context created (dim=%d)", llama_n_embd(embedding_model));
    return JNI_TRUE;
}

// ═══════════════════════════════════════════════════════════════
// EMBEDDING GENERATION - Get vector for text
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT jfloatArray JNICALL
Java_vectorDatabase_LlamaBridge_embedText(
        JNIEnv* env,
        jobject,
        jstring text_) {

    if (!embedding_model || !embedding_ctx) {
        LOGE("Embedding model not loaded");
        return nullptr;
    }

    const char* text = env->GetStringUTFChars(text_, 0);
    int text_len = strlen(text);

    // Tokenize - FIXED for latest llama.cpp API
    std::vector<llama_token> tokens(text_len + 32);
    const llama_vocab* vocab = llama_model_get_vocab(embedding_model);

    int n_tokens = llama_tokenize(
            vocab,
            text,
            text_len,
            tokens.data(),
            tokens.size(),
            true,
            false
    );

    env->ReleaseStringUTFChars(text_, text);

    if (n_tokens < 0) {
        LOGE("Tokenization failed");
        return nullptr;
    }

    if (n_tokens > 512) {
        n_tokens = 512;
        LOGD("Truncated to 512 tokens");
    }

    tokens.resize(n_tokens);

    // Create batch
    llama_memory_seq_rm(llama_get_memory(embedding_ctx), 0, 0, -1);
    llama_batch batch = llama_batch_init(n_tokens, 0, 1);
    batch.n_tokens = n_tokens;

    for (int i = 0; i < n_tokens; i++) {
        batch.token[i] = tokens[i];
        batch.pos[i] = i;
        batch.seq_id[i][0] = 0;
        batch.n_seq_id[i] = 1;
        batch.logits[i] = 0;
    }

    // Decode
    if (llama_decode(embedding_ctx, batch) != 0) {
        LOGE("Failed to decode");
        llama_batch_free(batch);
        return nullptr;
    }

    // Get embeddings (sequence-based for modern llama.cpp)
    const float* emb = llama_get_embeddings_seq(embedding_ctx, 0);
    if (!emb) {
        LOGE("Failed to get embeddings");
        llama_batch_free(batch);
        return nullptr;
    }

    int dim = llama_n_embd(embedding_model);

    // Copy to Java array
    jfloatArray result = env->NewFloatArray(dim);
    env->SetFloatArrayRegion(result, 0, dim, emb);

    llama_batch_free(batch);

    LOGD("Generated embedding: %d tokens -> %d dims", n_tokens, dim);
    return result;
}

// ═══════════════════════════════════════════════════════════════
// LLM MODEL - Load for text generation
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT jboolean JNICALL
Java_vectorDatabase_LlamaBridge_loadLLMModel(
        JNIEnv* env,
        jobject,
        jstring path_,
        jint n_ctx,
        jint n_gpu_layers) {

    const char* path = env->GetStringUTFChars(path_, 0);
    LOGI("Loading LLM model: %s (ctx=%d, GPU layers=%d)", path, n_ctx, n_gpu_layers);

    // Clean up existing
    if (llm_ctx) {
        llama_free(llm_ctx);
        llm_ctx = nullptr;
    }
    if (llm_model) {
        llama_free_model(llm_model);
        llm_model = nullptr;
    }

    // Model parameters
    llama_model_params model_params = llama_model_default_params();
    model_params.n_gpu_layers = n_gpu_layers;
    model_params.use_mmap = false;
    model_params.use_mlock = false;
    LOGI("Model file size: %lld bytes", (long long)strlen(path));
    LOGI("Attempting to load from: %s", path);
    LOGI("Attempting to load from: %s", path);
    // Load model
    llm_model = llama_model_load_from_file(path, model_params);
    env->ReleaseStringUTFChars(path_, path);

    if (!llm_model) {
        LOGE("Load failed - checking why...");
        LOGE("n_gpu_layers was: %d", n_gpu_layers);
        LOGE("use_mmap: %d, use_mlock: %d", model_params.use_mmap, model_params.use_mlock);
    }

    LOGI("LLM model loaded successfully");

    // Context parameters - FIXED: removed flash_attn
    llama_context_params ctx_params = llama_context_default_params();
    ctx_params.n_ctx = n_ctx;
    ctx_params.n_batch = 512;
    ctx_params.n_ubatch = 512;
    ctx_params.n_threads = std::min(4, (int)std::thread::hardware_concurrency());
    // flash_attn removed in latest llama.cpp
    ctx_params.offload_kqv = true;

    // Create context
    llm_ctx = llama_new_context_with_model(llm_model, ctx_params);

    if (!llm_ctx) {
        LOGE("Failed to create LLM context");
        llama_free_model(llm_model);
        llm_model = nullptr;
        return JNI_FALSE;
    }

    LOGI("LLM context created (ctx_size=%d)", n_ctx);
    return JNI_TRUE;
}

// ═══════════════════════════════════════════════════════════════
// TEXT GENERATION - Generate response
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT jstring JNICALL
Java_vectorDatabase_LlamaBridge_generate(
        JNIEnv* env,
        jobject,
        jstring prompt_,
        jint max_tokens,
        jfloat temperature,
        jfloat top_p) {

    if (!llm_model || !llm_ctx) {
        LOGE("LLM model not loaded");
        return env->NewStringUTF("[ERROR: Model not loaded]");
    }

    const char* prompt = env->GetStringUTFChars(prompt_, 0);
    int prompt_len = strlen(prompt);

    LOGD("Generating: max_tokens=%d, temp=%.2f, top_p=%.2f", max_tokens, temperature, top_p);

    // Tokenize prompt - FIXED for latest API
    std::vector<llama_token> tokens(prompt_len + 32);
    const llama_vocab* vocab = llama_model_get_vocab(llm_model);
    int n_tokens = llama_tokenize(
            vocab,
            prompt,
            prompt_len,
            tokens.data(),
            tokens.size(),
            true,   // add_special
            false   // parse_special
    );

    env->ReleaseStringUTFChars(prompt_, prompt);

    if (n_tokens < 0) {
        LOGE("Tokenization failed");
        return env->NewStringUTF("[ERROR: Tokenization failed]");
    }

    tokens.resize(n_tokens);
    int n_ctx = llama_n_ctx(llm_ctx);

    if (n_tokens >= n_ctx - max_tokens) {
        LOGE("Prompt too long: %d tokens (max: %d)", n_tokens, n_ctx - max_tokens);
        return env->NewStringUTF("[ERROR: Prompt too long]");
    }

    // Clear KV cache - FIXED: updated signature


    // Process prompt in batches
    llama_memory_seq_rm(llama_get_memory(llm_ctx), 0, 0, -1);

    const int batch_size = 512;
    for (int i = 0; i < n_tokens; i += batch_size) {
        int n_eval = std::min(batch_size, n_tokens - i);


        llama_batch batch = llama_batch_init(n_eval, 0, 1);
        batch.n_tokens = n_eval;

        for (int j = 0; j < n_eval; j++) {
            batch.token[j] = tokens[i + j];
            batch.pos[j] = i + j;
            batch.seq_id[j][0] = 0;
            batch.n_seq_id[j] = 1;
            batch.logits[j] = (i + j == n_tokens - 1) ? 1 : 0;
        }

        if (llama_decode(llm_ctx, batch) != 0) {
            LOGE("Failed to decode prompt");
            llama_batch_free(batch);
            return env->NewStringUTF("[ERROR: Decode failed]");
        }

        llama_batch_free(batch);
    }

    // Initialize sampler
    llama_sampler* sampler = llama_sampler_chain_init(llama_sampler_chain_default_params());
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(temperature));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(top_p, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(0));

    // Generate tokens
    std::string result;
    int n_cur = n_tokens;

    for (int i = 0; i < max_tokens; i++) {
        // Sample next token
        llama_token new_token = llama_sampler_sample(sampler, llm_ctx, -1);

        // Check for end of generation - FIXED: updated function
        if (llama_vocab_is_eog(vocab, new_token)) {
            LOGD("EOG detected at token %d", i);
            break;
        }

        // Convert token to text - FIXED: updated signature
        char buf[128];
        int n = llama_token_to_piece(vocab, new_token, buf, sizeof(buf), 0, false);
        if (n > 0) {
            result.append(buf, n);
        }

        // Accept token
        llama_sampler_accept(sampler, new_token);

        // Prepare next batch
        llama_batch batch = llama_batch_init(1, 0, 1);
        batch.n_tokens = 1;
        batch.token[0] = new_token;
        batch.pos[0] = n_cur;
        batch.seq_id[0][0] = 0;
        batch.n_seq_id[0] = 1;
        batch.logits[0] = 1;

        if (llama_decode(llm_ctx, batch) != 0) {
            LOGE("Failed to decode at token %d", i);
            llama_batch_free(batch);
            break;
        }

        llama_batch_free(batch);
        n_cur++;

        // Check context limit
        if (n_cur >= n_ctx - 1) {
            LOGD("Context limit reached");
            break;
        }
    }

    llama_sampler_free(sampler);

    LOGI("Generated %zu chars from %d tokens", result.size(), n_cur - n_tokens);
    return env->NewStringUTF(result.c_str());
}

// ═══════════════════════════════════════════════════════════════
// CLEANUP - Free resources
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT void JNICALL
Java_vectorDatabase_LlamaBridge_freeEmbeddingModel(JNIEnv* env, jobject) {
    if (embedding_ctx) {
        llama_free(embedding_ctx);
        embedding_ctx = nullptr;
    }
    if (embedding_model) {
        llama_free_model(embedding_model);
        embedding_model = nullptr;
    }
    LOGI("Embedding model freed");
}

extern "C"
JNIEXPORT void JNICALL
Java_vectorDatabase_LlamaBridge_freeLLMModel(JNIEnv* env, jobject) {
    if (llm_ctx) {
        llama_free(llm_ctx);
        llm_ctx = nullptr;
    }
    if (llm_model) {
        llama_free_model(llm_model);
        llm_model = nullptr;
    }
    LOGI("LLM model freed");
}

extern "C"
JNIEXPORT void JNICALL
Java_vectorDatabase_LlamaBridge_freeAll(JNIEnv* env, jobject thiz) {
    Java_vectorDatabase_LlamaBridge_freeEmbeddingModel(env, thiz);
    Java_vectorDatabase_LlamaBridge_freeLLMModel(env, thiz);

    if (backend_initialized) {
        llama_backend_free();
        backend_initialized = false;
    }
    LOGI("All resources freed");
}

// ═══════════════════════════════════════════════════════════════
// UTILITY - Get model info
// ═══════════════════════════════════════════════════════════════
extern "C"
JNIEXPORT jstring JNICALL
Java_vectorDatabase_LlamaBridge_getModelInfo(JNIEnv* env, jobject) {
    std::string info;

    if (embedding_model) {
        int dim = llama_n_embd(embedding_model);
        info += "Embedding: loaded, dim=" + std::to_string(dim) + "\n";
    } else {
        info += "Embedding: not loaded\n";
    }

    if (llm_model) {
        int ctx = llama_n_ctx(llm_ctx);
        info += "LLM: loaded, ctx=" + std::to_string(ctx);
    } else {
        info += "LLM: not loaded";
    }

    return env->NewStringUTF(info.c_str());
}