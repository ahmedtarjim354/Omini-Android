# Omini Android — Source Project

## কী আছে
- Jetpack Compose Android app
- YouTube Data API v3 search (৫০টি ফলাফল/পেজ, nextPageToken pagination)
- YouTube IFrame Player API ভিত্তিক WebView playback
- YouTube Base URL ও IFrame API URL Settings
- Gemini metadata classification filter
- Local keyword fallback filter
- Settings PIN lock
- Filter toggles
- YouTube external fallback button
- GitHub Actions APK build workflow
- iPhone presentation mockup আলাদা HTML ফাইলে (`presentation/iphone_mockup.html`), APK-তে অন্তর্ভুক্ত নয়

## Build
প্রয়োজন: JDK 17, Android SDK 35, Gradle 8.9

```bash
gradle assembleDebug
```

APK:
`app/build/outputs/apk/debug/app-debug.apk`

## GitHub Actions
`.github/workflows/android-build.yml` workflow চালু করে `Omini-Debug-APK` artifact ডাউনলোড করুন।

## API Settings
1. YouTube Data API v3 key
2. YouTube Base URL: `https://www.youtube.com`
3. YouTube IFrame API URL: `https://www.youtube.com/iframe_api`
4. Gemini API key

YouTube IFrame Player API-এর জন্য আলাদা API key প্রয়োজন হয় না। Data API key এবং Gemini key আলাদা।

## গুরুত্বপূর্ণ সীমাবদ্ধতা ও বাস্তবতা
- YouTube-এর embed-disabled/private/age/region restricted ভিডিও অ্যাপের WebView-তে নাও চলতে পারে। সে ক্ষেত্রে YouTube-এ খোলার fallback দেওয়া আছে; কোনো restriction bypass করা হয় না।
- Gemini ফিল্টার ভিডিওর metadata (title/channel/description) দেখে সিদ্ধান্ত নেয়; এটি সম্পূর্ণ ভিডিওর audio/frame পরীক্ষা করে না।
- Gemini-কে একেকটি ভিডিওর জন্য আলাদা request করা হয়েছে; ৫০টি ফলাফলে ধীরগতি ও API খরচ হতে পারে।
- API keys APK-তে সংরক্ষিত হলে সেগুলো reverse engineering করে বের করা সম্ভব। Production ব্যবহারে backend proxy, quota restriction ও key rotation ব্যবহার করুন।
- PIN SHA-256 hash হিসেবে local preferences-এ রাখা হয়; এটি enterprise-grade authentication নয়।
- এই source project এখানে তৈরি হয়েছে; বাস্তব Android device-এ playback ও সব API key দিয়ে end-to-end test করা হয়নি।
- Thumbnail URL data model-এ রাখা আছে; বর্তমান basic UI-তে remote image renderer যোগ করা হয়নি। Thumbnail দেখানোর জন্য পরবর্তী উন্নয়নে Coil/Glide যুক্ত করতে হবে।
