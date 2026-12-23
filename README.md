# Qwen AI Chat (Android)

An offline-first Android application scaffold for a local Qwen chat experience.

## Project status

### Phase 1 — Android project foundation
- Kotlin Android application with Jetpack Compose.
- Gradle Kotlin DSL project configuration.
- Android manifest and launcher activity.
- Java 17 toolchain, minimum Android 8.0 (API 26).

### Phase 2 — Main UI design
- Chat screen with message composer and conversation bubbles.
- Bottom navigation for Chat, Models, Library, and Settings.
- Model centre with small/large model placeholders.
- Knowledge library screen placeholder for future document import.
- Settings screen with model, embedding, and language choices.

## Planned configuration

- Model download: both model variants.
- Embeddings: both embedding options.
- App language: Bengali and English.
- Target experience: download models while online, then run supported models locally/offline.

## Not implemented yet

The current screens are UI scaffolding, not a functioning AI client. The following are still required:
- A compatible Android on-device Qwen inference runtime and verified model formats.
- Model download/import, storage checks, integrity verification, and model lifecycle.
- Embedding runtimes, local vector storage, retrieval, and document ingestion.
- Persisted settings and complete Bengali/English localization.
- Automated tests and a verified Android build.

The app deliberately does not pretend to generate model responses. Chat currently displays a clear placeholder until inference is integrated.

## Build

Open the project in Android Studio with JDK 17 and allow Gradle sync. Run on an Android 8.0+ device or emulator.
