# Local Qwen runtime bridge

The Android app now defines a local-only `QwenRuntime` contract and a JNI adapter for llama.cpp.

## Runtime target

The selected integration target is **llama.cpp + GGUF**, because the upstream project documents an Android binding and NDK build path. It supports loading a GGUF from app-private storage and generating tokens locally. See the upstream [Android guide](https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md).

## Important status

This repository commit adds the Kotlin runtime contract and guarded JNI adapter, but does **not** include a compiled `libqwen_llama.so`. Therefore model inference is not active yet. The app will report the missing native library instead of claiming that AI is working.

## Remaining native integration work

1. Pin a tested llama.cpp revision and vendor/build its Android native library with the Android NDK.
2. Implement JNI functions matching `LlamaCppRuntime`:
   - `nativeLoadModel(modelPath, contextSize)`
   - `nativeGenerate(prompt, maxTokens)`
   - `nativeUnloadModel()`
3. Package the resulting shared library for supported ABIs (initial target: `arm64-v8a`).
4. Test Qwen GGUF variants on physical devices, including memory and thermal behaviour.

Do not download arbitrary model files into the app. The model manager must verify source, format, size, and available storage before loading.
