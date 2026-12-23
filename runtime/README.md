# llama.cpp Android runtime integration

The app uses the upstream llama.cpp C API through JNI and GGUF model files.

## Pinned upstream source

- Repository: https://github.com/ggml-org/llama.cpp
- Revision: `b580dc116e822c85138c7dfcfc396ec60645cb23`
- Native output: `libqwen_llama.so`
- Initial Android ABI: `arm64-v8a`
- Minimum Android API: 28
- Native build: Android Gradle externalNativeBuild + CMake + NDK.
- CMake downloads the pinned source revision with FetchContent; first native build therefore requires internet access.

## Build settings

The CMake configuration uses a portable Android CPU build: `GGML_NATIVE=OFF`, `GGML_OPENMP=OFF`, `GGML_LLAMAFILE=OFF`, and `LLAMA_OPENSSL=OFF`. KleidiAI is enabled for the arm64-v8a target. No global CPU-specific `-march` flag is forced.

## Runtime flow

1. Build the Android project; CMake fetches and compiles llama.cpp and the JNI bridge.
2. Put a verified, compatible GGUF model at the app-private path `files/models/qwen.gguf`.
3. Open Models and tap Load model.
4. Send a prompt in Chat. Generation runs locally through llama.cpp.
5. Use Unload to release model memory.

Model download/import and compatibility verification are not implemented in this phase. The app intentionally does not bundle model weights.

## JNI implementation

`app/src/main/cpp/qwen_jni.cpp` implements model load, prompt tokenization, decode/sampling, token-to-text conversion, and unload using the pinned llama.cpp C API. A mutex prevents concurrent native operations on the single model context. The current implementation limits prompt tokenization to 512 tokens per request and defaults to CPU inference for compatibility.

## Automated build

GitHub Actions workflow `.github/workflows/android-build.yml` installs JDK 17, Android NDK 27.2.12479018, and CMake 3.22.1, then runs `assembleDebug`.

## Upstream references

- Android guide: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- Android NDK build options: https://github.com/ggml-org/llama.cpp/blob/master/docs/build.md
