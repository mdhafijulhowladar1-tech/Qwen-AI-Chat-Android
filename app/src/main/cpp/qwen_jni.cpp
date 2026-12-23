#include <jni.h>
#include <algorithm>
#include <cstdint>
#include <mutex>
#include <string>
#include <thread>
#include <vector>

#include "llama.h"

namespace {
std::mutex g_mutex;
llama_model * g_model = nullptr;
llama_context * g_context = nullptr;
const llama_vocab * g_vocab = nullptr;
bool g_backend_initialized = false;

std::string fromJava(JNIEnv * env, jstring value) {
    if (value == nullptr) return {};
    const char * chars = env->GetStringUTFChars(value, nullptr);
    if (chars == nullptr) return {};
    std::string result(chars);
    env->ReleaseStringUTFChars(value, chars);
    return result;
}

void releaseModel() {
    if (g_context != nullptr) {
        llama_free(g_context);
        g_context = nullptr;
    }
    if (g_model != nullptr) {
        llama_model_free(g_model);
        g_model = nullptr;
    }
    g_vocab = nullptr;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_example_qwenaichat_LlamaCppRuntime_nativeLoadModel(
        JNIEnv * env, jobject, jstring modelPath, jint contextSize) {
    std::lock_guard<std::mutex> lock(g_mutex);
    const std::string path = fromJava(env, modelPath);
    if (path.empty() || contextSize < 512 || contextSize > 32768) return JNI_FALSE;

    releaseModel();
    if (!g_backend_initialized) {
        llama_backend_init();
        g_backend_initialized = true;
    }

    llama_model_params modelParams = llama_model_default_params();
    modelParams.n_gpu_layers = 0; // portable CPU baseline for Android ARM64
    g_model = llama_model_load_from_file(path.c_str(), modelParams);
    if (g_model == nullptr) return JNI_FALSE;

    llama_context_params contextParams = llama_context_default_params();
    contextParams.n_ctx = static_cast<uint32_t>(contextSize);
    contextParams.n_batch = 512;
    contextParams.n_ubatch = 512;
    const unsigned int cores = std::thread::hardware_concurrency();
    const int threads = static_cast<int>(std::clamp(cores > 1 ? cores - 1 : 2U, 2U, 4U));
    contextParams.n_threads = threads;
    contextParams.n_threads_batch = threads;
    g_context = llama_init_from_model(g_model, contextParams);
    if (g_context == nullptr) {
        releaseModel();
        return JNI_FALSE;
    }

    g_vocab = llama_model_get_vocab(g_model);
    if (g_vocab == nullptr) {
        releaseModel();
        return JNI_FALSE;
    }
    return JNI_TRUE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_example_qwenaichat_LlamaCppRuntime_nativeGenerate(
        JNIEnv * env, jobject, jstring promptText, jint maxTokens) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_model == nullptr || g_context == nullptr || g_vocab == nullptr) {
        return env->NewStringUTF("");
    }
    const std::string prompt = fromJava(env, promptText);
    if (prompt.empty() || maxTokens < 1 || maxTokens > 4096) {
        return env->NewStringUTF("");
    }

    llama_memory_clear(llama_get_memory(g_context), true);

    int32_t tokenCount = llama_tokenize(
        g_vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        nullptr, 0, true, false
    );
    if (tokenCount == INT32_MIN) return env->NewStringUTF("");
    if (tokenCount < 0) tokenCount = -tokenCount;
    const int32_t contextLimit = static_cast<int32_t>(llama_n_ctx(g_context));
    if (tokenCount <= 0 || tokenCount >= contextLimit) {
        return env->NewStringUTF("");
    }
    const int32_t generationLimit = std::min(
        static_cast<int32_t>(maxTokens), contextLimit - tokenCount
    );
    if (generationLimit <= 0) return env->NewStringUTF("");

    std::vector<llama_token> tokens(static_cast<size_t>(tokenCount));
    const int32_t actualCount = llama_tokenize(
        g_vocab, prompt.c_str(), static_cast<int32_t>(prompt.size()),
        tokens.data(), tokenCount, true, false
    );
    if (actualCount <= 0) return env->NewStringUTF("");
    tokens.resize(static_cast<size_t>(actualCount));

    llama_batch promptBatch = llama_batch_get_one(tokens.data(), static_cast<int32_t>(tokens.size()));
    if (llama_decode(g_context, promptBatch) != 0) return env->NewStringUTF("");

    llama_sampler_chain_params samplerParams = llama_sampler_chain_default_params();
    llama_sampler * sampler = llama_sampler_chain_init(samplerParams);
    if (sampler == nullptr) return env->NewStringUTF("");
    llama_sampler_chain_add(sampler, llama_sampler_init_temp(0.7f));
    llama_sampler_chain_add(sampler, llama_sampler_init_top_p(0.9f, 1));
    llama_sampler_chain_add(sampler, llama_sampler_init_dist(LLAMA_DEFAULT_SEED));

    std::string output;
    for (int i = 0; i < generationLimit; ++i) {
        const llama_token token = llama_sampler_sample(sampler, g_context, -1);
        if (llama_vocab_is_eog(g_vocab, token)) break;

        std::vector<char> piece(256);
        int32_t pieceSize = llama_token_to_piece(g_vocab, token, piece.data(),
                                                  static_cast<int32_t>(piece.size()), 0, false);
        if (pieceSize < 0) {
            piece.resize(static_cast<size_t>(-pieceSize));
            pieceSize = llama_token_to_piece(g_vocab, token, piece.data(),
                                              static_cast<int32_t>(piece.size()), 0, false);
        }
        if (pieceSize > 0) output.append(piece.data(), static_cast<size_t>(pieceSize));

        llama_token nextToken = token;
        llama_batch nextBatch = llama_batch_get_one(&nextToken, 1);
        if (llama_decode(g_context, nextBatch) != 0) break;
    }

    llama_sampler_free(sampler);
    return env->NewStringUTF(output.c_str());
}

extern "C" JNIEXPORT void JNICALL
Java_com_example_qwenaichat_LlamaCppRuntime_nativeUnloadModel(JNIEnv *, jobject) {
    std::lock_guard<std::mutex> lock(g_mutex);
    releaseModel();
}
