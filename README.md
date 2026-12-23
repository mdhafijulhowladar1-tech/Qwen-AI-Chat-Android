# Qwen AI Chat (Android)

Offline-first Android app for running local Qwen GGUF models.

## 12-phase project tracker

| Phase | Scope | Code status |
|---|---|---|
| 1 | Android Project Foundation | Initial project created; build verification pending |
| 2 | Complete UI Design | Chat, Models, Library and Settings screens created; polish pending |
| 3 | Database & Settings | Room chat history and DataStore preferences implemented |
| 4 | Qwen AI Runtime Integration | llama.cpp CMake/JNI bridge added; native build/device test pending |
| 5 | Two Model Download & Management | Two official Qwen GGUF downloads, progress, pause/resume, checksum, storage and delete code added; device test pending |
| 6 | Offline AI Chat | Local Qwen chat flow, Qwen2.5 chat-template formatting and bounded recent-history context added; build/device verification pending |
| 7 | Both Embedding Systems | Dense n-gram and sparse token vectorizers, Room persistence, migration and cosine similarity search added; verification pending |
| 8 | PDF & Document Import | SAF picker, PDF/text extraction and local Room library added; verification pending |
| 9 | RAG & Knowledge Base | Not started |
| 10 | Bengali & English Support | Not started |
| 11 | Testing, Bug Fix & Optimization | Not started |
| 12 | Final APK, Release & GitHub Update | Not started |

**Workflow rule:** Finish the code for the current phase and push it to GitHub before moving on. Build and device verification will be done after the planned code phases, as requested.

## Phase 7 local embedding system

- Dense local vectors use hashed word and character n-gram features (384 dimensions).
- Sparse token vectors use hashed token features (2,048 dimensions).
- Both methods run fully offline, normalize vectors and support cosine-similarity ranking.
- Room database version 2 stores per-document chunk vectors for either or both methods; a 1-to-2 migration preserves existing chat history.
- Settings now offer Both local methods, Dense local vectors, Sparse token vectors or Disabled.
- These are lightweight lexical vectors, not transformer semantic embeddings. PDF chunking and RAG integration are planned for later phases. Build and device verification are pending.

## Phase 6 offline chat

- Chat requests are sent only to the loaded local llama.cpp runtime; there is no cloud/API fallback.
- Recent user and assistant turns are formatted using the Qwen2.5 ChatML markers and included with the new question.
- Prompt history is bounded to keep input within the current native runtime's conservative token limit.
- User and assistant messages continue to be stored in the local Room database; clearing chat removes the local conversation.
- Native inference, prompt-template compatibility and multi-turn quality still require the deferred Android build/device verification.

## Phase 5 model catalogue

The Models screen provides two official Qwen2.5 Instruct GGUF Q4_K_M options:

- Qwen2.5 0.5B Instruct — about 491 MB.
- Qwen2.5 1.5B Instruct — about 1.12 GB.

Model files download to app-private storage. The manager includes progress reporting, pause/resume using HTTP range requests, free-space checks, SHA-256 verification, load/unload integration and delete. Model weights are not committed to GitHub.

Official sources:
- https://huggingface.co/Qwen/Qwen2.5-0.5B-Instruct-GGUF
- https://huggingface.co/Qwen/Qwen2.5-1.5B-Instruct-GGUF

## Native runtime

The app uses llama.cpp revision `b580dc116e822c85138c7dfcfc396ec60645cb23` through a JNI bridge. The initial target is Android ARM64 (`arm64-v8a`). Native compilation and physical-device inference have not yet been verified.

See [runtime/README.md](runtime/README.md) for details.

## Phase 8 PDF and document import

- Android Storage Access Framework picker imports PDF, TXT, Markdown and CSV files without broad storage permission.
- PDF text extraction uses the Android PDFBox port. Text is extracted locally; no document is uploaded.
- Imported document metadata and extracted text are saved in Room (schema version 3); migration 2-to-3 preserves chat and embedding data.
- Library screen lists imported documents and supports local deletion, including embeddings associated with a deleted document.
- Import limits: 20 MB input, 200 PDF pages and 1,000,000 extracted characters. Scanned-image OCR is not included; PDFs must contain selectable text.
- RAG chunking, embedding generation during import and chat-grounded retrieval are deferred to Phase 9.
- Build and device verification remain pending as requested.
