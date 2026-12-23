# Phase 11 — Testing, Bug Fix & Optimization

## Changes in this phase

- Removed the native inference bridge's arbitrary 512-token prompt limit. Input is now bounded by the loaded context size.
- Capped generation to the remaining context capacity so generation does not intentionally exceed the context window.
- Release native model resources if the model vocabulary cannot be obtained.
- Added JUnit 4 and JVM unit tests for RAG chunking, prompt markers, retrieved-context injection, and low-score filtering.

## Verification status

- GitHub source updates: pushed.
- Automated unit tests: **not run**.
- Android Gradle build: **not run**.
- Native CMake/NDK build: **not run**.
- Device/emulator inference and memory testing: **not run**.

GitHub Actions workflows remain removed/disabled as requested. Do not treat this phase as passed until the project is built and the tests are run locally.

## Manual verification checklist

- [ ] Build debug APK locally in Android Studio.
- [ ] Run JVM unit tests.
- [ ] Install on an ARM64 Android device.
- [ ] Download each model and verify checksum completion.
- [ ] Load and unload each model repeatedly.
- [ ] Test Bengali and English prompts with short and long context.
- [ ] Import a text file and a selectable-text PDF; verify retrieval.
- [ ] Test low-storage, interrupted-download, and invalid-model cases.
- [ ] Confirm chat, settings, documents, and embeddings survive app restart.

## Known limitations

- Native inference is CPU-only in the current JNI configuration.
- Scanned PDF OCR is not implemented.
- Embedding vectors are lightweight local hash vectors, not transformer semantic embeddings.
- Bengali/English localization is partial; some runtime messages and model descriptions remain English.
