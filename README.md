# Qwen AI Chat (Android)

Offline-first Android application for running local Qwen2.5 GGUF models with llama.cpp.

## Project status

The implementation work for the 12 planned phases has been pushed to `main`. **The project has not yet passed a full Android build or device verification. No verified APK or signed release is available yet.**

| Phase | Scope | Current status |
|---|---|---|
| 1 | Android Project Foundation | Project structure and Gradle configuration added; build not verified |
| 2 | Complete UI Design | Compose Chat, Models, Library and Settings screens added; UI/device verification pending |
| 3 | Database & Settings | Room chat/document/embedding storage and DataStore preferences added; migration testing pending |
| 4 | Qwen AI Runtime Integration | llama.cpp JNI/CMake integration added; native build and inference not verified |
| 5 | Two Model Download & Management | Two Qwen2.5 GGUF model download flows, pause/resume, checksum and storage management added; device testing pending |
| 6 | Offline AI Chat | Local-only chat flow and ChatML prompt formatting added; inference not verified |
| 7 | Embedding System (Both) | Dense hashed n-gram and sparse hashed-token local vectors added; these are lexical vectors, not transformer embeddings |
| 8 | PDF & Document Import | SAF import for PDF/TXT/Markdown/CSV and local text extraction added; scanned-PDF OCR is not included |
| 9 | RAG & Knowledge Base | Chunking, local indexing and retrieved-context injection added; retrieval quality not verified |
| 10 | Bengali & English Support | Language setting and partial UI/runtime language support added; localization is incomplete |
| 11 | Testing, Bug Fix & Optimization | Native context-bound generation changes and JVM tests added; tests/build have not been run |
| 12 | Final APK, Release & GitHub Update | Release instructions and checklist added; APK/signing/release remain pending |

## Models

The app offers two Qwen2.5 Instruct GGUF Q4_K_M models:

- Qwen2.5 0.5B Instruct — approximately 491 MB.
- Qwen2.5 1.5B Instruct — approximately 1.12 GB.

Model files are downloaded to app-private storage and are not stored in this repository. Downloads require an internet connection; inference is designed to run locally after a model is downloaded.

Official model repositories:
- https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF
- https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Native runtime

- llama.cpp revision: `b580dc116e822c85138c7dfcfc396ec60645cb23`
- Initial native ABI target: `arm64-v8a`
- Current JNI configuration uses CPU inference.
- CMake fetches the pinned llama.cpp source during native configuration; the first build therefore needs network access.

Native compilation and physical-device inference have **not** been verified.

## Local build

Use Android Studio with Android SDK 35, Android NDK, CMake 3.22.1 and JDK 17.

1. Clone this repository and open it in Android Studio.
2. Allow Gradle sync and the pinned llama.cpp source fetch to finish.
3. Select the `app` configuration and an ARM64 Android device/emulator.
4. Choose **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
5. Android Studio will report the generated APK location. The usual debug output is `app/build/outputs/apk/debug/app-debug.apk`.

For a local command-line debug build, run `./gradlew :app:assembleDebug` (Windows: `gradlew.bat :app:assembleDebug`).

See [docs/RELEASE_GUIDE_BN.md](docs/RELEASE_GUIDE_BN.md) for signed-release preparation and verification.

## Build and workflow policy

GitHub Actions build workflows are intentionally absent. Do not add or run an Actions build workflow unless the repository owner explicitly changes this instruction. Builds and tests must be run locally when authorized.

## Important limitations

- No APK has been built or verified by this project workflow.
- Unit tests, Android Gradle build, CMake/NDK build and physical-device inference remain unverified.
- Only `arm64-v8a` is configured.
- Scanned-image PDF OCR is not implemented; PDFs need selectable text.
- Embeddings are lightweight hash-based lexical features, not transformer semantic embeddings.
- Bengali/English localization is partial.
- Model quality, memory use, thermal behavior and long-context stability need testing on real devices.

## Project QA

See [docs/PHASE_11_QA.md](docs/PHASE_11_QA.md) for the manual verification checklist and known QA gaps.
