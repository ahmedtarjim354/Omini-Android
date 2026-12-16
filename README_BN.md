# Omini Android App — আপডেটেড সোর্স

## এই সংস্করণে পরিবর্তন
- সার্চ বক্স হোমপেজেই স্থায়ীভাবে রাখা হয়েছে; আলাদা সার্চ পেজ খোলে না।
- YouTube Data API থেকে প্রতি পেজে সর্বোচ্চ ৫০টি ফলাফল আনা হয়। `আরও ফলাফল দেখুন` চাপলে পরের পেজ আনা হয়; API-এর `nextPageToken` শেষ হলে আর পেজ থাকবে না।
- গান/মুভি ফিল্টার Settings-এর ভেতরে রাখা হয়েছে।
- Settings-এ YouTube API Key, ঐচ্ছিক AI API Key ফিল্ড এবং গান/মুভি ফিল্টার আছে। AI API Key ফিল্ডটি সংরক্ষণ করে, কিন্তু এই সংস্করণে AI ফিচারের সঙ্গে সংযুক্ত নয়।
- ভিডিও প্লেয়ার WebView-এর বদলে YouTube-এর অনুমোদিত IFrame embed ব্যবহার করে; ল্যান্ডস্কেপ মোডে খোলে এবং YouTube player-এর fullscreen custom view সমর্থনের ব্যবস্থা যোগ করা হয়েছে।
- Omini-এর নিজস্ব launcher icon যোগ করা হয়েছে।
- Saved videos এবং search history রাখা হয়েছে।

## Build
Android Studio-তে `Omini` ফোল্ডার খুলুন। JDK 17, Android SDK 35 এবং Gradle plugin dependencies প্রয়োজন।

## API Key
1. https://console.cloud.google.com/
2. একটি project তৈরি/নির্বাচন করুন।
3. YouTube Data API v3 enable করুন।
4. Credentials থেকে API key তৈরি করুন।
5. Omini → Settings-এ key বসিয়ে Save করুন।

## সীমাবদ্ধতা ও গুরুত্বপূর্ণ কথা
- YouTube Search API প্রতি request-এ সর্বোচ্চ ৫০টি ফলাফল দেয়। এই অ্যাপ পরবর্তী পেজগুলো ধারাবাহিকভাবে আনে; তবে YouTube API যত পেজ/কোটা দেয় তার বেশি পাওয়া সম্ভব নয়।
- গান/মুভি ফিল্টার category ID, title, description ও tags-এর শব্দভিত্তিক অনুমান। এটি শতভাগ নির্ভুল classifier নয়।
- AI API Key field শুধু সংরক্ষণ করে; AI service call এখনো বাস্তবায়িত হয়নি।
- YouTube playback-এর জন্য ইন্টারনেট ও YouTube-এর embed অনুমতি প্রয়োজন। কিছু ভিডিও embedding বন্ধ রাখলে অ্যাপের মধ্যে চলবে না।
- API key Android app-এ সম্পূর্ণ গোপন নয়। Google Cloud Console-এ API restriction দিন।
- YouTube-এর নিজস্ব UI হুবহু কপি করা হয়নি; Omini-এর নিজস্ব ডিজাইন রাখা হয়েছে।
