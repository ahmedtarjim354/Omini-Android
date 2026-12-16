# Omini Master Checklist

## Included in this source
- [x] Android full-screen responsive Compose home UI
- [x] YouTube Data API v3 key field
- [x] YouTube base URL field (default https://www.youtube.com)
- [x] YouTube IFrame Player API URL field (default https://www.youtube.com/iframe_api)
- [x] Gemini API key field
- [x] YouTube search, up to 50 results per page
- [x] nextPageToken pagination
- [x] IFrame Player API WebView player
- [x] Play controls supplied by YouTube player
- [x] Retry and open-in-YouTube fallback
- [x] Gemini metadata classification
- [x] Local keyword filter fallback
- [x] Education, music, movies, Shorts, fan/romance edits, Bangladesh natok toggles
- [x] Settings PIN gate
- [x] Persistent API/filter settings
- [x] GitHub Actions APK build
- [x] Separate iPhone HTML presentation mockup outside APK

## Not yet implemented / requires further work
- [ ] Remote thumbnail rendering in Android UI (thumbnail URLs are retrieved and stored, but not drawn)
- [ ] Fullscreen custom WebChromeClient view handling and orientation switching
- [ ] Fingerprint/device-credential biometric unlock (PIN gate is implemented)
- [ ] Password recovery via verified device credential
- [ ] Search history
- [ ] Cache/offline support
- [ ] Backend proxy for protecting API keys
- [ ] Robust batched Gemini classification (current code uses sequential calls and can be slow)
- [ ] Device testing for YouTube embed policies, API quotas, and playback

These unchecked items are not claimed as implemented. The YouTube API and platform restrictions cannot be bypassed.
