package com.example.qwenaichat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Local-only text generation contract. No network endpoint is used.
 */
interface QwenRuntime {
    val isAvailable: Boolean
    suspend fun loadModel(modelFile: File, contextSize: Int = 4096)
    suspend fun generate(prompt: String, maxTokens: Int = 512): String
    suspend fun unload()
}

/**
 * JNI bridge backed by llama.cpp. CMake fetches a pinned upstream revision
 * and builds libqwen_llama.so for arm64-v8a as part of the Android build.
 */
class LlamaCppRuntime : QwenRuntime {
    private var loaded = false

    override val isAvailable: Boolean
        get() = nativeLibraryAvailable

    override suspend fun loadModel(modelFile: File, contextSize: Int) {
        check(isAvailable) { "Native llama.cpp library is not available in this APK." }
        require(modelFile.isFile) { "Model file not found: ${modelFile.absolutePath}" }
        require(contextSize in 512..32768) { "Context size must be between 512 and 32768." }
        withContext(Dispatchers.IO) {
            check(nativeLoadModel(modelFile.absolutePath, contextSize)) {
                "Could not load this GGUF model. Verify the file and available device memory."
            }
            loaded = true
        }
    }

    override suspend fun generate(prompt: String, maxTokens: Int): String {
        check(loaded) { "Load a local Qwen GGUF model first." }
        require(prompt.isNotBlank()) { "Prompt cannot be empty." }
        require(maxTokens in 1..4096) { "maxTokens must be between 1 and 4096." }
        return withContext(Dispatchers.Default) {
            nativeGenerate(prompt, maxTokens).also {
                check(it.isNotBlank()) { "The local model returned no text. Try a shorter prompt or another compatible GGUF." }
            }
        }
    }

    override suspend fun unload() {
        if (loaded && isAvailable) withContext(Dispatchers.IO) { nativeUnloadModel() }
        loaded = false
    }

    private external fun nativeLoadModel(modelPath: String, contextSize: Int): Boolean
    private external fun nativeGenerate(prompt: String, maxTokens: Int): String
    private external fun nativeUnloadModel()

    companion object {
        private val nativeLibraryAvailable: Boolean = try {
            System.loadLibrary("qwen_llama")
            true
        } catch (_: UnsatisfiedLinkError) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
