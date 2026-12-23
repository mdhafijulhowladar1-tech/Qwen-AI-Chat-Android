package com.example.qwenaichat

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * App-facing contract for local text generation.
 * Implementations must never send prompts or model data to a remote service.
 */
interface QwenRuntime {
    val isAvailable: Boolean
    suspend fun loadModel(modelFile: File, contextSize: Int = 4096)
    suspend fun generate(prompt: String, maxTokens: Int = 512): String
    suspend fun unload()
}

/**
 * JNI adapter contract for a llama.cpp Android shared library named
 * libqwen_llama.so. The native library is intentionally optional in this
 * commit: Android Studio builds remain usable before the NDK library is added.
 */
class LlamaCppRuntime : QwenRuntime {
    private var loaded = false

    override val isAvailable: Boolean
        get() = nativeLibraryAvailable

    override suspend fun loadModel(modelFile: File, contextSize: Int) {
        check(isAvailable) {
            "Native Qwen runtime is not packaged. Build and add libqwen_llama.so for this device ABI."
        }
        require(modelFile.isFile) { "Model file does not exist." }
        require(contextSize in 512..32768) { "Context size must be between 512 and 32768." }
        withContext(Dispatchers.IO) {
            check(nativeLoadModel(modelFile.absolutePath, contextSize)) {
                "The model could not be loaded. Check its GGUF format and device memory."
            }
            loaded = true
        }
    }

    override suspend fun generate(prompt: String, maxTokens: Int): String {
        check(loaded) { "Load a Qwen model before generating text." }
        require(prompt.isNotBlank()) { "Prompt cannot be empty." }
        require(maxTokens in 1..4096) { "maxTokens must be between 1 and 4096." }
        return withContext(Dispatchers.Default) {
            nativeGenerate(prompt, maxTokens).also {
                check(it.isNotBlank()) { "The local runtime returned an empty response." }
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
