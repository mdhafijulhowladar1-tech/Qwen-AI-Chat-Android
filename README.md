# Qwen AI Chat (Android)

An offline-first Android app starter for a local Qwen chat experience.

## Current status

This is the first committed Android project scaffold. It includes:
- Kotlin + Jetpack Compose Android application
- Chat screen and message composer
- Settings screen with the planned choices:
  - Model download: both models
  - Embeddings: both options
  - App language: Bengali and English
- No network permission is requested by the starter manifest.

## Important

The local Qwen inference engine, model files/download manager, tokenizer, and embedding runtime are **not integrated yet**. The current chat screen shows a clear placeholder instead of pretending to generate AI responses. The settings are UI selections only and are not yet persisted.

## Build

Open this repository in Android Studio (JDK 17, Android Gradle Plugin 8.7.3) and let Gradle sync. Then run the app on an Android 8.0+ device or emulator.

## Next implementation steps

1. Choose and integrate a compatible on-device inference runtime for the required Qwen model formats.
2. Add safe model download/import, storage checks, and model integrity verification.
3. Add local embedding model support and retrieval storage.
4. Persist language/model settings and add Bengali/English localization.
5. Add tests and verify builds on physical Android devices.
