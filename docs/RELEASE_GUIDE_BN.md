# Final APK ও Signed Release Guide (বাংলা)

## GitHub-এ কী যোগ হয়েছে

- Gradle release signing configuration environment variable থেকে signing তথ্য নেয়।
- GitHub Actions workflow JVM test চালিয়ে signed release APK তৈরি ও artifact হিসেবে সংরক্ষণ করে।
- Keystore/password repository-তে commit হয় না; workflow keystore-টি runner-এর temporary directory-তে রাখে।
- `.gitignore` signing file ও local build output বাদ দেয়।

## ১. GitHub Secrets একবার সেট করুন

নিজের Android signing keystore নিরাপদে তৈরি করে সেটির backup রাখুন। keystore ফাইলকে Base64-এ encode করে নিচের secret-এ দিন; মূল keystore বা password chat/commit-এ দেবেন না।

Repository → **Settings → Secrets and variables → Actions → New repository secret** থেকে এই চারটি secret যোগ করুন:

| Secret name | Value |
|---|---|
| `ANDROID_KEYSTORE_BASE64` | JKS/keystore ফাইলের Base64 text |
| `ANDROID_KEYSTORE_PASSWORD` | Keystore password |
| `ANDROID_KEY_ALIAS` | Key alias |
| `ANDROID_KEY_PASSWORD` | Key password |

এই মানগুলো শুধু GitHub-এর secret form-এ নিজে বসাবেন। Secret তৈরি হওয়ার পরে GitHub সাধারণত তার আসল value আর দেখায় না।

## ২. Signed APK workflow চালান

1. Repository-এর **Actions** tab খুলুন।
2. **Android Signed Release** workflow নির্বাচন করুন।
3. **Run workflow** চাপুন।
4. সব ধাপ সফল হলে run-এর **Artifacts** অংশ থেকে `Qwen-AI-Chat-signed-release` ডাউনলোড করুন।

অথবা `v*` pattern-এর tag push করলে workflow স্বয়ংক্রিয়ভাবে চলবে।

## ৩. Workflow কী করে

- JDK 17 ও Android SDK 35 প্রস্তুত করে।
- CMake 3.22.1 এবং Android NDK install করে।
- প্রয়োজনীয় চারটি secret আছে কি না যাচাই করে।
- runner-এর temporary directory-তে keystore decode করে।
- JVM tests চালায়।
- `:app:assembleRelease` দিয়ে signed APK তৈরি করে।
- APK-কে ১৪ দিনের workflow artifact হিসেবে আপলোড করে।

## ৪. গুরুত্বপূর্ণ সীমাবদ্ধতা

- Secrets যোগ না করা পর্যন্ত signed workflow সফল হবে না।
- CI build সফল হওয়া মানেই physical device-এ install/inference যাচাই সম্পন্ন নয়।
- APK install করে chat, model download/load, Bengali/English response এবং document import আলাদাভাবে পরীক্ষা করতে হবে।
- Keystore হারালে ভবিষ্যৎ update-এ একই signing identity বজায় রাখা কঠিন/অসম্ভব হতে পারে। একাধিক নিরাপদ backup রাখুন।
- Keystore/password কখনো repository, issue, log বা chat-এ প্রকাশ করবেন না।
