# Qwen AI Chat (Android)

Offline-first Android application for a local Qwen chat experience.

## Completed project phases

### Phase 1 — Android foundation
- Kotlin + Jetpack Compose project, Gradle Kotlin DSL, Java 17.
- Minimum Android API 26.

### Phase 2 — Main UI
- Chat, Models, Library, and Settings screens.
- Small/large model selection UI and Bengali/English preference UI.

### Phase 3 — Database and settings
- Room database stores chat messages on-device.
- Chat history is observed as a Flow and restored after app restart.
- Clear-chat action deletes the local conversation.
- Preferences DataStore persists model, embedding, and language selections.
- Android backup is disabled so app chat data is not included in device backup.

### Phase 4 — Qwen runtime integration (bridge layer)
- Added a `QwenRuntime` interface for local model loading, generation, and unloading.
- Added a guarded JNI adapter contract for a llama.cpp-based native library named `libqwen_llama.so`.
- The app detects whether the native library is packaged and shows an honest runtime status.
- Prompts and model paths are not sent to a remote inference service.

## Runtime status — native engine still required

**This repository does not yet contain the compiled llama.cpp native library or model weights.** The JNI bridge is an integration boundary, not a completed inference engine. Consequently, this build cannot generate real Qwen answers yet. The next runtime task is to pin and build llama.cpp with the Android NDK, implement the three JNI methods documented in [runtime/README.md](runtime/README.md), and package the shared library for the target ABI.

The upstream llama.cpp project documents Android Studio and Android NDK paths:
https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md

Initial native ABI target: `arm64-v8a`. Actual model variants must be verified for GGUF compatibility, memory use, and performance on the target phone before being offered as downloads.

## Still planned
- Native llama.cpp library build and real model inference.
- Safe model download/import, integrity checks, storage checks, and model lifecycle.
- Both embedding runtimes, local vector storage, document ingestion, and retrieval.
- Full Bengali and English localization.
- Automated tests and a verified Android build.

## Build
Open the repository in Android Studio with JDK 17, sync Gradle, and run on an Android 8.0+ device or emulator. Native inference remains unavailable until the native library is built and packaged.
