# Qwen AI Chat (Android)

Offline-first Android app scaffold for running local Qwen GGUF models.

## Project phases

- **Phase 1 — Foundation:** Kotlin, Compose, Gradle Kotlin DSL, Java 17, Android API 28+.
- **Phase 2 — UI:** Chat, Models, Library, Settings screens.
- **Phase 3 — Database/settings:** Room chat history, DataStore preferences, clear history, Android backup disabled.
- **Phase 4 — Qwen runtime:** llama.cpp pinned-source CMake build, JNI model loading, local token generation and unload, ARM64 Android target.

## Phase 4 runtime details

The app builds `libqwen_llama.so` from upstream llama.cpp revision `b580dc116e822c85138c7dfcfc396ec60645cb23` using Android NDK and CMake. The Kotlin runtime loads a GGUF file from app-private storage and sends prompts directly to the local native engine. No hosted inference API is used.

Expected model path: `files/models/qwen.gguf` inside the app's private files directory. Open Models and tap Load model, then chat. Model download/import is a later phase; model weights are not included in this repository.

**Build and device testing are still required.** Native integration code has been committed, but the first Android Gradle/NDK build and physical-device inference test have not yet been confirmed. Model compatibility, available RAM, and thermal performance depend on the selected GGUF and device.

## Build

Open in Android Studio with JDK 17, Android SDK, NDK 27.2.12479018, and CMake 3.22.1 installed. The first native build fetches the pinned llama.cpp source and needs internet access. Initial ABI: `arm64-v8a`. A GitHub Actions workflow builds the debug APK on pushes and pull requests.

See [runtime/README.md](runtime/README.md) for the native build and test flow.
