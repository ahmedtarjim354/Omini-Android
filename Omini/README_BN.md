# Omini Android App

Omini হলো YouTube Data API v3 দিয়ে ভিডিও খোঁজার এবং YouTube-এর অনুমোদিত IFrame Player দিয়ে ভিডিও চালানোর একটি Android Studio starter project।

## যা আছে
- YouTube ভিডিও সার্চ (YouTube Data API v3)
- ভিডিও thumbnail, title ও channel name
- YouTube IFrame Embedded Player
- Settings থেকে API key যোগ/পরিবর্তন/মুছে ফেলা
- Saved videos (বুকমার্ক)
- Recent search history
- বিষয়ভিত্তিক দ্রুত সার্চ chips (Gaming, Learning, News, Science)
- গান/মুভি ধরনের ভিডিও লুকানোর জন্য চালু/বন্ধ করা যায় এমন ফিল্টার
- নেটওয়ার্ক/API error message

## Android Studio-তে চালানোর নিয়ম
1. ZIP extract করুন।
2. Android Studio খুলে **Open** নির্বাচন করুন এবং `Omini` ফোল্ডারটি খুলুন।
3. Gradle Sync শেষ হতে দিন।
4. Android ফোনে USB debugging চালু করে Run চাপুন, অথবা Emulator ব্যবহার করুন।
5. অ্যাপ খুলে Settings আইকনে গিয়ে API key বসিয়ে Save করুন।

## API key তৈরি
1. Google Cloud Console: https://console.cloud.google.com/
2. একটি project তৈরি/নির্বাচন করুন।
3. APIs & Services → Library থেকে **YouTube Data API v3** enable করুন।
4. APIs & Services → Credentials → Create Credentials → API key।
5. key কপি করে Omini → Settings-এ দিন।

## গুরুত্বপূর্ণ
- এই project-এ কোনো API key দেওয়া নেই। নিজের key যোগ করতে হবে।
- YouTube Data API quota/usage limit প্রযোজ্য।
- API key Android অ্যাপের মধ্যে ব্যবহার করলে দক্ষ ব্যবহারকারী সেটি বের করতে পারে। Google Cloud Console-এ API restriction এবং উপযুক্ত application restriction দিন। Production app-এর জন্য server-side proxy/backend বিবেচনা করুন।
- YouTube ভিডিও YouTube IFrame Player দিয়েই চালানো হয়। ডাউনলোড, direct media extraction বা YouTube player controls/branding সরানো নেই।
- YouTube-এর homepage/recommendation feed-এর হুবহু কপি নয়: প্রথম স্ক্রিনে `popular` query-র view-count ordered search results দেখানো হয়। YouTube Data API সাধারণ YouTube Home feed-এর ব্যক্তিগত recommendation stream সরবরাহ করে না।
- YouTube API Services Terms এবং Developer Policies মেনে ব্যবহার করুন: https://developers.google.com/youtube/terms/api-services-terms-of-service
- YouTube-এর নিজস্ব UI/branding হুবহু নকল করবেন না; Omini-এর নিজস্ব পরিচিতি ও layout রাখুন।

## Build note
প্রকল্পটি Android Gradle Plugin 8.7.3, Kotlin 2.0.21, JDK 17 এবং compileSdk 35 ব্যবহার করে। Android Studio-তে প্রথমবার খোলার সময় প্রয়োজনীয় Gradle dependencies ইন্টারনেট থেকে ডাউনলোড হবে।

## গান ও মুভি ফিল্টার সম্পর্কে
- হোমপেজে "গান ও মুভি ফিল্টার" ডিফল্টভাবে চালু থাকে; Settings নয়, হোমপেজ থেকেই চালু/বন্ধ করা যায়।
- এটি ভিডিওর title ও channel name-এ পরিচিত গান/মুভি-সম্পর্কিত শব্দ খুঁজে ভিডিও লুকায়।
- YouTube Data API সাধারণ সার্চ ফলাফলে প্রতিটি ভিডিওর জন্য নির্ভুল "এটি গান/মুভি" লেবেল দেয় না। তাই এটি শতভাগ নিশ্চয়তা নয়: কোনো গান/মুভির নাম নিরপেক্ষ হলে বাদ নাও পড়তে পারে, আবার খবর/শিক্ষামূলক ভিডিওর শিরোনামে ওই শব্দ থাকলে ভুল করে লুকাতে পারে।
- খবর, শিক্ষা, বিজ্ঞান, প্রযুক্তি, খেলাধুলা ও অন্যান্য সাধারণ ভিডিও দেখানোর জন্য ফিল্টারটি বানানো হয়েছে; এটি ইসলামিক/ধর্মীয় বিষয়কে আলাদা করে বাদ দেয় না।


## উন্নত গান/মুভি কনটেন্ট ফিল্টার
ফিল্টার চালু থাকলে Omini:
- YouTube category ID `10` (Music) এবং `30` (Movies) সরাসরি বাদ দেয়।
- ভিডিওর title, description, tags এবং channel name একসঙ্গে পরীক্ষা করে।
- "official music video", "full song", "full movie", "trailer", "গান", "মুভি", "সিনেমা" ইত্যাদি বাংলা/ইংরেজি শব্দ ও phrase দেখে স্কোর নির্ধারণ করে।
- খবর, ব্যাখ্যামূলক ভিডিও, শিক্ষা, বিজ্ঞান, প্রযুক্তি, ইসলামিক আলোচনা ও documentary-র মতো তথ্যভিত্তিক কনটেন্টকে অকারণে বাদ না দেওয়ার চেষ্টা করে।
- সার্চে সর্বোচ্চ ৫০টি ফলাফল নেয়, তারপর বিস্তারিত category/tags আনতে YouTube `videos.list` ব্যবহার করে।

### ফিল্টারের সীমাবদ্ধতা
YouTube API কোনো ভিডিওর জন্য "এটি গান/মুভি" এমন সর্বজনীন ও নির্ভুল classification দেয় না। তাই এটি নিয়মভিত্তিক বহু-সংকেত ফিল্টার, AI-ভিত্তিক নিশ্চয়তা নয়। কোনো মিউজিক ভিডিওর title/description/tags-এ এসব সংকেত না থাকলে সেটি বাদ নাও পড়তে পারে। আবার কোনো সংবাদে সিনেমা/গানের প্রসঙ্গ থাকলে ভুলভাবে বাদ পড়ার সম্ভাবনাও আছে। হোমপেজের filter switch দিয়ে ফিল্টার বন্ধ/চালু করা যায়।
