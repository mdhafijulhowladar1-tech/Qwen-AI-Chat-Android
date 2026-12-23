# GitHub Actions থেকে CI-signed APK (বাংলা)

## কীভাবে কাজ করবে

- GitHub Actions workflow নিজে থেকেই প্রতিবার নতুন temporary Android signing keystore তৈরি করবে।
- Keystore শুধু ওই GitHub-hosted runner-এর temporary directory-তে থাকবে।
- কোনো keystore বা password Git repository-তে commit হবে না।
- JVM tests চালিয়ে release variant build হবে এবং APK artifact হিসেবে আপলোড হবে।
- কোনো GitHub Actions secret যোগ করার প্রয়োজন নেই।

## APK তৈরি করার নিয়ম

1. Repository-এর **Actions** tab খুলুন।
2. **Android CI-Signed APK** workflow নির্বাচন করুন।
3. **Run workflow** চাপুন।
4. সব ধাপ সফল হলে run-এর **Artifacts** অংশ থেকে `Qwen-AI-Chat-CI-signed-test-APK` ডাউনলোড করুন।

অথবা `v*` pattern-এর tag push করলে workflow স্বয়ংক্রিয়ভাবে চলবে।

## খুব গুরুত্বপূর্ণ: এটি production signing নয়

প্রতিটি workflow run-এ আলাদা signing key তৈরি হয়। তাই একবারের APK পরেরবারের APK দিয়ে update-install করা যাবে না; Android signature mismatch দেখাবে। এটি build পরীক্ষা ও সাময়িক test install-এর জন্য।

স্থায়ীভাবে Play Store-এ প্রকাশ বা ব্যবহারকারীদের নিয়মিত update দেওয়ার জন্য একই private keystore দরকার। সেই স্থায়ী key কখনো public repository-তে রাখা উচিত নয়; GitHub Actions Secrets-এ রাখা নিরাপদ পদ্ধতি।

## Build সফল হলেও যা পরীক্ষা করতে হবে

- বাস্তব ARM64 Android device-এ install।
- Qwen model download এবং load।
- Offline inference।
- Bengali/English response।
- Document import এবং memory ব্যবহার।
