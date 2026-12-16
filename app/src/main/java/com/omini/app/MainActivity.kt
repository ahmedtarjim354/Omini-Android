package com.omini.app

import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.ConsoleMessage
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

data class VideoItem(
    val id: String,
    val title: String,
    val channel: String,
    val description: String,
    val thumbnail: String
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(12, 14, 21)
        window.navigationBarColor = android.graphics.Color.rgb(12, 14, 21)
        setContent { OminiApp() }
    }
}

private val OminiBg = Color(0xFF0C0E15)
private val OminiPanel = Color(0xFF181D29)
private val OminiBlue = Color(0xFF7795FF)

@Composable
fun OminiApp() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("omini_prefs", 0) }
    val scope = rememberCoroutineScope()

    var youtubeKey by remember { mutableStateOf(prefs.getString("youtube_key", "") ?: "") }
    var geminiKey by remember { mutableStateOf(prefs.getString("gemini_key", "") ?: "") }
    var baseUrl by remember { mutableStateOf(prefs.getString("base_url", "https://www.youtube.com") ?: "https://www.youtube.com") }
    var playerApiUrl by remember { mutableStateOf(prefs.getString("player_api_url", "https://www.youtube.com/iframe_api") ?: "https://www.youtube.com/iframe_api") }

    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var nextPageToken by remember { mutableStateOf("") }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("YouTube API Key যোগ করে সার্চ শুরু করুন।") }
    var showSettings by remember { mutableStateOf(false) }
    var showFilters by remember { mutableStateOf(false) }
    var passwordDialog by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf("") }

    var filterEducation by remember { mutableStateOf(prefs.getBoolean("filter_education", true)) }
    var filterMusic by remember { mutableStateOf(prefs.getBoolean("filter_music", true)) }
    var filterMovies by remember { mutableStateOf(prefs.getBoolean("filter_movies", true)) }
    var filterShorts by remember { mutableStateOf(prefs.getBoolean("filter_shorts", true)) }
    var filterEdits by remember { mutableStateOf(prefs.getBoolean("filter_edits", true)) }
    var allowBanglaNatok by remember { mutableStateOf(prefs.getBoolean("allow_natok", true)) }

    val lockHash = prefs.getString("settings_pin_hash", null)

    fun saveSettings() {
        prefs.edit()
            .putString("youtube_key", youtubeKey.trim())
            .putString("gemini_key", geminiKey.trim())
            .putString("base_url", baseUrl.trim().trimEnd('/'))
            .putString("player_api_url", playerApiUrl.trim())
            .putBoolean("filter_education", filterEducation)
            .putBoolean("filter_music", filterMusic)
            .putBoolean("filter_movies", filterMovies)
            .putBoolean("filter_shorts", filterShorts)
            .putBoolean("filter_edits", filterEdits)
            .putBoolean("allow_natok", allowBanglaNatok)
            .apply()
    }

    fun doSearch(token: String = "") {
        if (youtubeKey.isBlank()) {
            message = "প্রথমে Settings-এ YouTube Data API v3 Key দিন।"
            showSettings = true
            return
        }
        if (query.isBlank()) {
            message = "সার্চ করার জন্য বিষয় লিখুন।"
            return
        }
        scope.launch {
            loading = true
            message = "ভিডিও খোঁজা হচ্ছে..."
            try {
                val result = YouTubeRepository.search(
                    apiKey = youtubeKey,
                    baseUrl = baseUrl,
                    query = query,
                    pageToken = token
                )
                val filtered = if (geminiKey.isNotBlank()) {
                    GeminiFilter.filter(
                        geminiKey, result.first,
                        filterEducation, filterMusic, filterMovies,
                        filterShorts, filterEdits, allowBanglaNatok
                    )
                } else {
                    result.first.filter { video ->
                        LocalRules.keep(
                            video, filterEducation, filterMusic,
                            filterMovies, filterShorts, filterEdits, allowBanglaNatok
                        )
                    }
                }
                videos = if (token.isBlank()) filtered else videos + filtered
                nextPageToken = result.second
                message = if (filtered.isEmpty()) {
                    "এই পৃষ্ঠায় ফিল্টারের পর কোনো ভিডিও পাওয়া যায়নি। অন্য সার্চ বা ফিল্টার চেষ্টা করুন।"
                } else {
                    "${filtered.size}টি ভিডিও পাওয়া গেছে।"
                }
            } catch (e: Exception) {
                message = "সমস্যা: ${e.message ?: "ভিডিও খোঁজা যায়নি"}"
            } finally {
                loading = false
            }
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = OminiBlue,
        background = OminiBg,
        surface = OminiPanel,
        onBackground = Color.White,
        onSurface = Color.White
    )) {
        Surface(Modifier.fillMaxSize(), color = OminiBg) {
            when {
                selectedVideo != null -> PlayerScreen(
                    video = selectedVideo!!,
                    baseUrl = baseUrl,
                    playerApiUrl = playerApiUrl,
                    onBack = { selectedVideo = null }
                )
                showSettings -> SettingsScreen(
                    youtubeKey = youtubeKey, onYoutubeKey = { youtubeKey = it },
                    geminiKey = geminiKey, onGeminiKey = { geminiKey = it },
                    baseUrl = baseUrl, onBaseUrl = { baseUrl = it },
                    playerApiUrl = playerApiUrl, onPlayerApiUrl = { playerApiUrl = it },
                    onSave = { saveSettings(); showSettings = false },
                    onCancel = { showSettings = false },
                    pinExists = lockHash != null,
                    onSetPin = { newPin ->
                        prefs.edit().putString("settings_pin_hash", sha256(newPin)).apply()
                    }
                )
                showFilters -> FilterScreen(
                    education = filterEducation, onEducation = { filterEducation = it },
                    music = filterMusic, onMusic = { filterMusic = it },
                    movies = filterMovies, onMovies = { filterMovies = it },
                    shorts = filterShorts, onShorts = { filterShorts = it },
                    edits = filterEdits, onEdits = { filterEdits = it },
                    natok = allowBanglaNatok, onNatok = { allowBanglaNatok = it },
                    onSave = { saveSettings(); showFilters = false }
                )
                else -> HomeScreen(
                    query = query,
                    onQuery = { query = it },
                    videos = videos,
                    loading = loading,
                    message = message,
                    hasMore = nextPageToken.isNotBlank(),
                    onSearch = { videos = emptyList(); nextPageToken = ""; doSearch() },
                    onMore = { doSearch(nextPageToken) },
                    onVideo = { selectedVideo = it },
                    onSettings = {
                        pin = ""
                        pinError = ""
                        passwordDialog = true
                    },
                    onFilters = { showFilters = true }
                )
            }
        }

        if (passwordDialog) {
            AlertDialog(
                onDismissRequest = { passwordDialog = false },
                title = { Text(if (lockHash == null) "Settings PIN তৈরি করুন" else "Settings আনলক") },
                text = {
                    Column {
                        Text(if (lockHash == null) "প্রথমবার একটি ৪–১২ সংখ্যার PIN তৈরি করুন।" else "তোমার Settings PIN লিখুন।")
                        Spacer(Modifier.height(10.dp))
                        OutlinedTextField(
                            value = pin, onValueChange = { pin = it.filter(Char::isDigit).take(12) },
                            label = { Text("PIN") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions.Default,
                            singleLine = true
                        )
                        if (pinError.isNotBlank()) Text(pinError, color = Color(0xFFFF7777))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        if (pin.length < 4) {
                            pinError = "কমপক্ষে ৪টি সংখ্যা দিন।"
                        } else if (lockHash == null) {
                            prefs.edit().putString("settings_pin_hash", sha256(pin)).apply()
                            passwordDialog = false
                            showSettings = true
                        } else if (sha256(pin) == lockHash) {
                            passwordDialog = false
                            showSettings = true
                        } else {
                            pinError = "PIN সঠিক নয়।"
                        }
                    }) { Text(if (lockHash == null) "তৈরি করুন" else "আনলক") }
                },
                dismissButton = { TextButton(onClick = { passwordDialog = false }) { Text("বাতিল") } }
            )
        }
    }
}

@Composable
private fun HomeScreen(
    query: String,
    onQuery: (String) -> Unit,
    videos: List<VideoItem>,
    loading: Boolean,
    message: String,
    hasMore: Boolean,
    onSearch: () -> Unit,
    onMore: () -> Unit,
    onVideo: (VideoItem) -> Unit,
    onSettings: () -> Unit,
    onFilters: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(OminiBg)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Omini", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onFilters) { Icon(Icons.Default.FilterAlt, "Filters", tint = Color.White) }
            IconButton(onClick = onSettings) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = query, onValueChange = onQuery,
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("শিক্ষামূলক ভিডিও খুঁজুন...") },
                shape = RoundedCornerShape(14.dp)
            )
            Spacer(Modifier.width(8.dp))
            Button(onClick = onSearch, contentPadding = PaddingValues(13.dp)) {
                Icon(Icons.Default.Search, "Search")
            }
        }
        Text(message, color = Color.LightGray, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(videos, key = { it.id }) { video ->
                VideoCard(video = video, onClick = { onVideo(video) })
            }
            if (hasMore) {
                item {
                    Button(onClick = onMore, modifier = Modifier.fillMaxWidth(), enabled = !loading) {
                        Text("আরও ভিডিও দেখুন")
                    }
                }
            }
        }
    }
}

@Composable
private fun VideoCard(video: VideoItem, onClick: () -> Unit) {
    Column(
        Modifier.fillMaxWidth()
            .background(OminiPanel, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(10.dp)
    ) {
        // Thumbnail URL is displayed through a WebView-free remote image placeholder.
        // The official thumbnail is also available from video.thumbnail in the data model.
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                .background(Color(0xFF252C3B), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text("▶", fontSize = 42.sp, color = Color.White)
        }
        Spacer(Modifier.height(9.dp))
        Text(video.title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2)
        Spacer(Modifier.height(4.dp))
        Text(video.channel, color = Color.LightGray, fontSize = 12.sp, maxLines = 1)
    }
}

@Composable
private fun SettingsScreen(
    youtubeKey: String, onYoutubeKey: (String) -> Unit,
    geminiKey: String, onGeminiKey: (String) -> Unit,
    baseUrl: String, onBaseUrl: (String) -> Unit,
    playerApiUrl: String, onPlayerApiUrl: (String) -> Unit,
    onSave: () -> Unit, onCancel: () -> Unit,
    pinExists: Boolean, onSetPin: (String) -> Unit
) {
    var showKey by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(OminiBg).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onCancel) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
            Text("Omini Settings", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
        Text("API Configuration", color = OminiBlue, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = youtubeKey, onValueChange = onYoutubeKey,
            modifier = Modifier.fillMaxWidth(), label = { Text("YouTube Data API v3 Key") },
            placeholder = { Text("AIza...") }, singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = baseUrl, onValueChange = onBaseUrl,
            modifier = Modifier.fillMaxWidth(), label = { Text("YouTube Base URL") },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = playerApiUrl, onValueChange = onPlayerApiUrl,
            modifier = Modifier.fillMaxWidth(), label = { Text("YouTube IFrame Player API URL") },
            singleLine = true
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = geminiKey, onValueChange = onGeminiKey,
            modifier = Modifier.fillMaxWidth(), label = { Text("Gemini API Key") },
            placeholder = { Text("Gemini API Key") }, singleLine = true
        )
        Spacer(Modifier.height(10.dp))
        Text("IFrame Player API-এর জন্য আলাদা API Key প্রয়োজন হয় না। YouTube Data API Key এবং Gemini Key আলাদা।", color = Color.LightGray, fontSize = 12.sp)
        Spacer(Modifier.weight(1f))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save Settings") }
    }
}

@Composable
private fun FilterScreen(
    education: Boolean, onEducation: (Boolean) -> Unit,
    music: Boolean, onMusic: (Boolean) -> Unit,
    movies: Boolean, onMovies: (Boolean) -> Unit,
    shorts: Boolean, onShorts: (Boolean) -> Unit,
    edits: Boolean, onEdits: (Boolean) -> Unit,
    natok: Boolean, onNatok: (Boolean) -> Unit,
    onSave: () -> Unit
) {
    Column(Modifier.fillMaxSize().background(OminiBg).padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onSave) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
            Text("Gemini Video Filters", fontSize = 21.sp, fontWeight = FontWeight.Bold)
        }
        FilterRow("শিক্ষামূলক ভিডিও অগ্রাধিকার", education, onEducation)
        FilterRow("গান ও মিউজিক বাদ", music, onMusic)
        FilterRow("সিনেমা, ট্রেলার ও ক্লিপ বাদ", movies, onMovies)
        FilterRow("অশিক্ষামূলক Shorts / Reels বাদ", shorts, onShorts)
        FilterRow("Idol / Romance / Couple Edit বাদ", edits, onEdits)
        FilterRow("বাংলাদেশি নাটক অনুমোদন", natok, onNatok)
        Spacer(Modifier.weight(1f))
        Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) { Text("Save Filters") }
    }
}

@Composable
private fun FilterRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 7.dp)
            .background(OminiPanel, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, modifier = Modifier.weight(1f), fontSize = 14.sp)
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PlayerScreen(
    video: VideoItem,
    baseUrl: String,
    playerApiUrl: String,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var status by remember(video.id) { mutableStateOf("YouTube Player লোড হচ্ছে...") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(video.id) {
        onDispose {
            webView?.apply {
                stopLoading()
                loadUrl("about:blank")
                (parent as? ViewGroup)?.removeView(this)
                destroy()
            }
            webView = null
        }
    }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(
            Modifier.fillMaxWidth().background(Color(0xFF11141C)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back", tint = Color.White) }
            Text("Omini Player", color = Color.White, fontWeight = FontWeight.Bold)
        }
        AndroidView(
            modifier = Modifier.fillMaxWidth().weight(1f),
            factory = { ctx ->
                WebView(ctx).apply {
                    webView = this
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.loadsImagesAutomatically = true
                    settings.useWideViewPort = true
                    settings.loadWithOverviewMode = true
                    settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage): Boolean {
                            status = consoleMessage.message()
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView, url: String) {
                            status = "Player প্রস্তুত হলে Play চাপুন।"
                        }
                        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
                            if (request.isForMainFrame) status = "লোডিং সমস্যা: ${error.description}"
                        }
                    }
                    val safeBase = baseUrl.trim().trimEnd('/').ifBlank { "https://www.youtube.com" }
                    val safePlayerApi = playerApiUrl.trim().ifBlank { "https://www.youtube.com/iframe_api" }
                    val html = """
                        <!doctype html><html><head>
                        <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
                        <style>html,body,#player{margin:0;width:100%;height:100%;background:#000;overflow:hidden}#player{position:absolute;inset:0}</style>
                        </head><body><div id="player"></div>
                        <script>
                        var tag=document.createElement('script');tag.src='${safePlayerApi}';document.head.appendChild(tag);
                        function onYouTubeIframeAPIReady(){
                          new YT.Player('player',{
                            width:'100%',height:'100%',videoId:'${video.id}',
                            playerVars:{autoplay:0,controls:1,playsinline:1,rel:0,fs:1,enablejsapi:1},
                            events:{
                              onReady:function(){document.title='OMINI_READY';},
                              onError:function(e){document.title='OMINI_YT_ERROR_'+e.data;}
                            }
                          });
                        }
                        </script></body></html>
                    """.trimIndent()
                    loadDataWithBaseURL(safeBase, html, "text/html", "UTF-8", null)
                }
            }
        )
        Text(status, color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { webView?.reload() }) { Text("Retry") }
            TextButton(onClick = {
                val url = "https://www.youtube.com/watch?v=${video.id}"
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            }) { Text("YouTube-এ খুলুন") }
        }
        Text(video.title, color = Color.White, modifier = Modifier.padding(12.dp), maxLines = 2)
    }
}

private object YouTubeRepository {
    suspend fun search(
        apiKey: String,
        baseUrl: String,
        query: String,
        pageToken: String
    ): Pair<List<VideoItem>, String> = withContext(Dispatchers.IO) {
        val params = buildString {
            append("part=snippet&type=video&maxResults=50")
            append("&q=").append(URLEncoder.encode(query, "UTF-8"))
            append("&key=").append(URLEncoder.encode(apiKey, "UTF-8"))
            if (pageToken.isNotBlank()) append("&pageToken=").append(URLEncoder.encode(pageToken, "UTF-8"))
        }
        val endpoint = "https://www.googleapis.com/youtube/v3/search?$params"
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 20000
            requestMethod = "GET"
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                .bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val reason = runCatching { JSONObject(body).getJSONObject("error").getString("message") }.getOrDefault(body)
                throw IllegalStateException("YouTube API ($code): $reason")
            }
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: JSONArray()
            val list = buildList {
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    val id = item.optJSONObject("id")?.optString("videoId").orEmpty()
                    val snippet = item.optJSONObject("snippet") ?: JSONObject()
                    if (id.isNotBlank()) {
                        val thumbs = snippet.optJSONObject("thumbnails")
                        val thumb = thumbs?.optJSONObject("high")?.optString("url")
                            ?: thumbs?.optJSONObject("medium")?.optString("url").orEmpty()
                        add(VideoItem(
                            id = id,
                            title = snippet.optString("title"),
                            channel = snippet.optString("channelTitle"),
                            description = snippet.optString("description"),
                            thumbnail = thumb
                        ))
                    }
                }
            }
            list to root.optString("nextPageToken", "")
        } finally {
            connection.disconnect()
        }
    }
}

private object LocalRules {
    fun keep(
        video: VideoItem,
        education: Boolean,
        music: Boolean,
        movies: Boolean,
        shorts: Boolean,
        edits: Boolean,
        natok: Boolean
    ): Boolean {
        val text = (video.title + " " + video.description + " " + video.channel).lowercase()
        val banglaNatok = listOf("natok", "নাটক", "bangla drama").any { text.contains(it) }
        if (banglaNatok && natok) return true
        if (music && listOf("song", "music", "official audio", "lyrics", "গান", "গজল").any { text.contains(it) }) return false
        if (movies && listOf("movie", "film", "trailer", "teaser", "cinema", "দ সিনেমা").any { text.contains(it) }) return false
        if (shorts && listOf("#shorts", "shorts", "reels", "tiktok").any { text.contains(it) }) return false
        if (edits && listOf("couple edit", "romantic edit", "fan edit", "idol edit").any { text.contains(it) }) return false
        if (education) {
            val educational = listOf("learn", "lesson", "tutorial", "education", "lecture", "science", "math", "history", "শিক্ষা", "পাঠ", "ক্লাস")
            if (educational.none { text.contains(it) }) return false
        }
        return true
    }
}

private object GeminiFilter {
    suspend fun filter(
        apiKey: String,
        videos: List<VideoItem>,
        education: Boolean,
        music: Boolean,
        movies: Boolean,
        shorts: Boolean,
        edits: Boolean,
        natok: Boolean
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=${URLEncoder.encode(apiKey, "UTF-8")}"
        val output = mutableListOf<VideoItem>()
        for (video in videos) {
            val prompt = """
                Classify this YouTube video for a content filter. Use only provided metadata, do not claim to watch the video.
                User rules: educationPriority=$education, excludeMusic=$music, excludeMoviesAndTrailers=$movies,
                excludeNonEducationalShorts=$shorts, excludeNonEducationalFanRomanceEdits=$edits,
                allowBangladeshiNatok=$natok.
                Return ONLY JSON: {"allow":true or false,"reason":"short reason"}.
                Title: ${video.title}
                Channel: ${video.channel}
                Description: ${video.description.take(1200)}
            """.trimIndent()
            val requestBody = JSONObject()
                .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                .put("generationConfig", JSONObject().put("temperature", 0.1).put("responseMimeType", "application/json"))
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15000
                readTimeout = 25000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            try {
                conn.outputStream.use { it.write(requestBody.toString().toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                val response = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    .bufferedReader().use { it.readText() }
                if (code !in 200..299) throw IllegalStateException("Gemini API ($code): $response")
                val text = JSONObject(response).getJSONArray("candidates")
                    .getJSONObject(0).getJSONObject("content").getJSONArray("parts")
                    .getJSONObject(0).getString("text")
                val decision = JSONObject(text)
                if (decision.optBoolean("allow", false)) output.add(video)
            } finally {
                conn.disconnect()
            }
        }
        output
    }
}

private fun sha256(value: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(value.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
}
