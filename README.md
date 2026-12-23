# Qwen AI Chat (Android)

Offline-first Android application for running local Qwen2.5 GGUF models with llama.cpp.

## Project status

The implementation work for the 12 planned phases has been pushed to `main`. The Android build and real-device verification still need to pass before the app can be called production-ready.

## Models

The app offers two Qwen2.5 Instruct GGUF Q4_K_M models:
- Qwen2.5 0.5B Instruct — approximately 491 MB.
- Qwen2.5 1.5B Instruct — approximately 1.12 GB.

Model files are downloaded to app-private storage and are not stored in this repository. Downloads require an internet connection; inference is designed to run locally after a model is downloaded.

## Native runtime

- llama.cpp revision: `b580dc116e822c85138c7dfcfc396ec60645cb23`
- Initial native ABI target: `arm64-v8a`
- Current JNI configuration uses CPU inference.
- CMake fetches the pinned llama.cpp source during native configuration; the first build therefore needs network access.

## Local build

Use Android Studio with Android SDK 35, Android NDK, CMake 3.22.1 and JDK 17. For a debug build run `./gradlew :app:assembleDebug`.

## GitHub Actions CI-signed test APK

The repository includes `.github/workflows/android-release.yml`. Run it manually from the Actions tab or push a `v*` tag. It runs JVM tests, generates a temporary signing key on the GitHub-hosted runner, builds the release variant and uploads the APK artifact.

**Important:** no keystore or password is committed to Git. The temporary signing key is newly generated for every workflow run and is not retained. This produces a signed test APK without configuring repository secrets, but it is **not a stable production signing identity**. An APK from a later run cannot update-install over an APK signed by a previous run. Do not distribute this CI-signed APK as a production release. For production updates, use one permanent private keystore stored securely in GitHub Actions Secrets.

See [docs/RELEASE_GUIDE_BN.md](docs/RELEASE_GUIDE_BN.md) for details.

## Important limitations

- A successful CI build does not replace installation and inference testing on a physical ARM64 Android device.
- Only `arm64-v8a` is configured.
- Scanned-image PDF OCR is not implemented; PDFs need selectable text.
- Embeddings are lightweight hash-based lexical features, not transformer semantic embeddings.
- Bengali/English localization is partial.
- Model quality, memory use, thermal behavior and long-context stability need testing on real devices.
