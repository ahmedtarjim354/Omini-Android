# Omini Android

## ফিচার
- YouTube Data API v3 দিয়ে সার্চ; প্রতি পেজে সর্বোচ্চ ৫০টি ফলাফল এবং `nextPageToken` দিয়ে পরবর্তী পেজ লোড। API quota/availability অনুযায়ী ফলাফল সীমাবদ্ধ।
- এক কলামে পূর্ণ-প্রস্থ 16:9 থাম্বনেইলসহ ভিডিও ফিড।
- YouTube IFrame Player API-ভিত্তিক প্লেয়ার, ফুলস্ক্রিন WebChromeClient এবং YouTube-এ খোলার fallback। Embedding বন্ধ থাকলে ভিডিও অ্যাপের মধ্যে চলবে না।
- Settings প্রথমবার পাসওয়ার্ড দিয়ে সুরক্ষিত; পরবর্তীবার পাসওয়ার্ড অথবা Android Biometric/Device Credential দিয়ে আনলক। পাসওয়ার্ড ভুলে গেলে ডিভাইসের বায়োমেট্রিক/স্ক্রিন-লক যাচাইয়ের পর নতুন পাসওয়ার্ড সেট করা যায়।
- Gemini API দিয়ে ভিডিওর metadata ও thumbnail image-ভিত্তিক কনটেন্ট শ্রেণিবিন্যাস; গান, মুভি এবং অশিক্ষামূলক short/reel বাদ দেওয়ার নিয়ম। বাংলাদেশের নাটক অনুমোদনের পছন্দ রয়েছে।

## সেটআপ
1. Google Cloud Console-এ YouTube Data API v3 চালু করে API key তৈরি করুন।
2. Google AI Studio থেকে Gemini API key তৈরি করুন (Gemini filter ব্যবহার করতে চাইলে)।
3. APK চালিয়ে Settings খুলুন। প্রথমবার Settings password তৈরি করুন, তারপর API key-গুলো দিন।
4. Gemini filter চালু রাখতে Gemini key দিন। Gemini key না থাকলে local keyword/category filter কাজ করবে।

## গুরুত্বপূর্ণ সীমাবদ্ধতা
- YouTube Search API প্রতি অনুরোধে সর্বোচ্চ ৫০টি ফলাফল দেয়। অ্যাপ `nextPageToken` থাকলে পরবর্তী পেজ আনে; এটি অসীম ফলাফল বা সীমাহীন quota নয়। YouTube quota শেষ হলে আর ফলাফল আসবে না।
- Gemini এখানে title, description, tags এবং thumbnail দেখে অনুমান করে; পুরো ভিডিওর সব frame/audio বিশ্লেষণ করে না। ভুল শ্রেণিবিন্যাস হতে পারে। Gemini অনুরোধে অতিরিক্ত latency ও API usage/cost হতে পারে।
- YouTube ভিডিওর owner embedding বন্ধ করে রাখলে বা YouTube restriction থাকলে embedded player চলবে না। তখন YouTube app/browser fallback ব্যবহার করুন। কোনো কোডই এসব restriction bypass করতে পারে না।
- API key APK-তে রাখা নিরাপদ নয়; production-এ নিজের backend proxy এবং Google Cloud API restrictions ব্যবহার করুন।
- পাসওয়ার্ড PBKDF2-HMAC-SHA256 দিয়ে salted hash আকারে রাখা হয়। Forgot password flow Android biometric/device credential যাচাই চায়; ফোনে সেটি কনফিগার না থাকলে reset হবে না।

## Build
GitHub Actions-এ JDK 17, Android SDK 35 এবং Gradle 8.9 দিয়ে `gradle assembleDebug` চালান। এই সোর্স এখানে Android device-এ install করে end-to-end playback test করা হয়নি; APK বানিয়ে বাস্তব ফোনে embedding-অনুমোদিত একটি public ভিডিও দিয়ে পরীক্ষা করতে হবে।
