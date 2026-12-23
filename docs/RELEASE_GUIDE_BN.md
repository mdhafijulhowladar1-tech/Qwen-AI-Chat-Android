# Final APK and Release Guide (বাংলা)

## বর্তমান অবস্থা

এই repository-তে অ্যাপের source code আছে, কিন্তু এখনো কোনো APK build করে যাচাই করা হয়নি। তাই এই মুহূর্তে verified APK বা signed release দেওয়া যাচ্ছে না। GitHub Actions workflow ইচ্ছাকৃতভাবে বন্ধ/অনুপস্থিত রাখা হয়েছে; কোনো Actions build চালাবেন না।

## ১. Android Studio দিয়ে Debug APK

প্রয়োজন:
- Android Studio
- JDK 17
- Android SDK Platform 35
- Android NDK এবং CMake 3.22.1
- প্রথমবার Gradle/CMake dependency download করার জন্য internet

ধাপ:
1. GitHub থেকে repository clone/download করে Android Studio-তে project open করুন।
2. Gradle sync শেষ হতে দিন।
3. SDK/NDK/CMake অনুপস্থিত থাকলে Android Studio SDK Manager থেকে install করুন।
4. **Build → Build Bundle(s) / APK(s) → Build APK(s)** নির্বাচন করুন।
5. Build সফল হলে Android Studio-এর notification থেকে APK folder খুলুন।

সাধারণ output path:
`app/build/outputs/apk/debug/app-debug.apk`

বিকল্প command:
- macOS/Linux: `./gradlew :app:assembleDebug`
- Windows: `gradlew.bat :app:assembleDebug`

## ২. Signed Release APK

Release দেওয়ার আগে debug build এবং tests সফলভাবে চালান, ARM64 Android device-এ model download/load/chat পরীক্ষা করুন।

1. Android Studio-তে **Build → Generate Signed Bundle / APK** খুলুন।
2. **APK** নির্বাচন করুন।
3. নিজের keystore তৈরি করুন বা আগে থেকে থাকা keystore নির্বাচন করুন।
4. Keystore password, key alias ও key password নিরাপদে সংরক্ষণ করুন।
5. Release build variant নির্বাচন করে build শেষ করুন।

**গুরুত্বপূর্ণ নিরাপত্তা:** keystore, password, signing key, `local.properties` বা secret কোনো GitHub commit-এ যোগ করবেন না। Keystore হারালে ভবিষ্যৎ update-এ একই signing identity ব্যবহার করা কঠিন/অসম্ভব হতে পারে। Keystore-এর encrypted backup নিরাপদ জায়গায় রাখুন।

## ৩. Release-এর আগে যাচাই

- [ ] Gradle sync সফল
- [ ] `./gradlew test` সফল
- [ ] `./gradlew :app:assembleDebug` সফল
- [ ] CMake/NDK native library `arm64-v8a` build সফল
- [ ] APK ARM64 Android device-এ install হয়
- [ ] দুইটি GGUF model download এবং SHA-256 verification সফল
- [ ] Model load, chat, unload এবং পুনরায় load সফল
- [ ] Bengali/English response যাচাই
- [ ] PDF/TXT/Markdown/CSV import এবং RAG retrieval যাচাই
- [ ] App restart-এর পর chat/settings/documents অক্ষত থাকে
- [ ] Signed release APK install এবং launch পরীক্ষা
- [ ] APK-এর SHA-256 checksum তৈরি ও release notes-এ যোগ

## ৪. Release version

বর্তমান Gradle version:
- `versionCode = 1`
- `versionName = "0.3.0"`

প্রথম successful QA-এর পরে পরবর্তী release-এর জন্য versionCode বাড়ান এবং versionName ঠিক করুন। যাচাইয়ের আগে version-কে production-ready বলে ঘোষণা করবেন না।

## ৫. GitHub Release

Signed APK local build ও install-test সফল হওয়ার পর GitHub repository-এর **Releases → Draft a new release** থেকে tag, release notes এবং APK attach করুন। APK না থাকলে release-এ APK download link তৈরি করবেন না।

## ৬. বর্তমান প্রযুক্তিগত সীমাবদ্ধতা

- Native inference CPU-only এবং ARM64 target।
- Scanned PDF OCR নেই।
- Embedding হলো lightweight hash-based lexical vector; transformer semantic embedding নয়।
- Bengali/English localization আংশিক।
- Build, JVM tests এবং real-device inference এখনো independently verify করতে হবে।
