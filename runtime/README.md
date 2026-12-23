# llama.cpp Android runtime and model management

The app uses the upstream llama.cpp C API through JNI and GGUF model files.

## Native runtime

- Upstream repository: https://github.com/ggml-org/llama.cpp
- Pinned revision: `b580dc116e822c85138c7dfcfc396ec60645cb23`
- Native output: `libqwen_llama.so`
- Initial Android ABI: `arm64-v8a`
- Minimum Android API: 28
- Build: Android Gradle externalNativeBuild + CMake + NDK.

## Local embedding options

Two lightweight offline lexical-vector methods are available: dense hashed word/character n-grams (384 dimensions) and sparse hashed token vectors (2,048 dimensions). Both are normalized and can be ranked with cosine similarity. Embeddings are stored locally in Room and can be generated independently or together for document chunks. They are not transformer-based semantic embeddings; PDF chunking and RAG wiring are deferred to later phases. Build and device verification are pending.

## Offline chat behavior

The chat layer formats recent local user/assistant turns with the Qwen2.5 ChatML prompt markers before calling the JNI runtime. It adds a short system instruction, bounds retained history and sends no prompt to a remote service. Room stores the conversation locally. This is code-level integration only: the prompt template, native inference and memory limits still need build and device verification.

## Two-model catalogue

The Models screen offers two official Qwen GGUF downloads, both Q4_K_M:

| Model | Approximate download |
|---|---:|
| Qwen2.5 0.5B Instruct | 491 MB |
| Qwen2.5 1.5B Instruct | 1.12 GB |

The app downloads from the official Qwen Hugging Face repositories. Source files and SHA-256 values are pinned in `ModelManager.kt`.

- 0.5B model card/files: https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF
- 1.5B model card/files: https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Model manager behavior

- Stores models in app-private `files/models/`; no broad external-storage permission is requested.
- Downloads the two model files independently.
- Shows byte progress and percentage when the server reports a total size.
- Pause leaves a partial `.part` file; Resume requests the remaining byte range when supported.
- Checks available device storage before starting.
- Verifies the completed file using a pinned SHA-256 checksum before making it loadable.
- Supports delete and re-download.
- Download requires internet; completed model files can be loaded without internet.

## Load a model

1. Open Models while online.
2. Download either or both models.
3. Wait until checksum verification finishes and the card shows Downloaded.
4. Tap Load on the model to use it with the local llama.cpp runtime.
5. Unload the active model before removing it.

## Current limitations

Model downloads and file management are implemented in code, but have not yet been exercised in an Android build or on a device. The current UI uses the two fixed official Q4_K_M files; model selection/import of arbitrary GGUF files, background downloads after app closure, and detailed network retry policy are not part of this phase.

## Native build

The first native build fetches the pinned llama.cpp source and needs internet access. See the Android build workflow at `.github/workflows/android-build.yml`.

## PDF and document import (Phase 8)

The Android Storage Access Framework picker accepts PDF, TXT, Markdown and CSV documents. PDF text extraction uses `com.tom-roush:pdfbox-android`; plain text formats are decoded locally as UTF-8. Extracted content and metadata are stored in the Room `imported_documents` table (database version 3). Import limits are 20 MB input, 200 PDF pages and 1,000,000 extracted characters. Scanned PDFs without a text layer need OCR, which is not included. Chunking, embedding and retrieval are planned for Phase 9. This code has not yet been build- or device-verified.
