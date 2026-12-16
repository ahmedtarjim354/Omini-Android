package com.omini.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.view.View
import android.widget.FrameLayout
import android.app.Activity
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URLEncoder
import java.net.URL

private const val PREFS = "omini_preferences"
private const val KEY_API = "youtube_api_key"
private const val KEY_AI_API = "ai_api_key"
private const val KEY_SAVED = "saved_video_ids"
private const val KEY_SEARCHES = "recent_searches"
private const val KEY_FILTER = "block_music_movies"

data class VideoItem(
    val id: String, val title: String, val channel: String, val thumbnail: String,
    val publishedAt: String = "", val description: String = "",
    val tags: List<String> = emptyList(), val categoryId: String = ""
)
data class SearchPage(val videos: List<VideoItem>, val nextPageToken: String?)

class MainActivity : ComponentActivity() {
    private var previousOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    fun enterPlayerOrientation() {
        previousOrientation = requestedOrientation
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
    }
    fun leavePlayerOrientation() { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OminiApp() }
    }
}

@Composable
fun OminiApp() {
    val context = LocalContext.current
    val activity = context as? MainActivity
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var apiKey by remember { mutableStateOf(prefs.getString(KEY_API, "") ?: "") }
    var aiKey by remember { mutableStateOf(prefs.getString(KEY_AI_API, "") ?: "") }
    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var nextPageToken by remember { mutableStateOf<String?>(null) }
    var currentQuery by remember { mutableStateOf("popular") }
    var currentIsHome by remember { mutableStateOf(true) }
    var savedIds by remember { mutableStateOf(readStringSet(prefs, KEY_SAVED)) }
    var recentSearches by remember { mutableStateOf(readStringList(prefs, KEY_SEARCHES)) }
    var selectedTab by remember { mutableStateOf("Home") }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Settings থেকে YouTube API key যোগ করুন।") }
    var showSettings by remember { mutableStateOf(false) }
    var blockMusicMovies by remember { mutableStateOf(prefs.getBoolean(KEY_FILTER, true)) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }

    suspend fun loadVideos(searchTerm: String, isHome: Boolean = false, append: Boolean = false) {
        if (apiKey.isBlank()) { message = "প্রথমে Settings থেকে YouTube Data API key যোগ করুন।"; videos = emptyList(); return }
        if (loading || loadingMore) return
        if (append && nextPageToken == null) return
        if (append) loadingMore = true else { loading = true; message = ""; nextPageToken = null }
        try {
            val token = if (append) nextPageToken else null
            val page = withContext(Dispatchers.IO) { YouTubeApi.search(apiKey.trim(), searchTerm, isHome, token) }
            val filtered = if (blockMusicMovies) page.videos.filterNot { ContentFilter.isMusicOrMovie(it) } else page.videos
            videos = if (append) (videos + filtered).distinctBy { it.id } else filtered
            nextPageToken = page.nextPageToken
            currentQuery = searchTerm
            currentIsHome = isHome
            if (videos.isEmpty()) message = "কোনো ফলাফল পাওয়া যায়নি। অন্য শব্দ দিয়ে সার্চ করুন।"
        } catch (e: Exception) {
            message = "ভিডিও লোড করা যায়নি: ${e.message ?: "Network/API error"}"
            if (!append) videos = emptyList()
        } finally { loading = false; loadingMore = false }
    }

    fun runSearch(term: String) {
        val clean = term.trim()
        if (clean.isNotEmpty()) {
            query = clean
            recentSearches = (listOf(clean) + recentSearches.filterNot { it.equals(clean, true) }).take(20)
            prefs.edit().putString(KEY_SEARCHES, recentSearches.joinToString("\n")).apply()
            selectedTab = "Home"
            scope.launch { loadVideos(clean) }
        }
    }

    LaunchedEffect(apiKey) {
        if (apiKey.isNotBlank() && videos.isEmpty()) loadVideos("popular", true)
    }
    BackHandler(enabled = selectedVideo != null) {
        selectedVideo = null
        activity?.leavePlayerOrientation()
    }

    MaterialTheme(colorScheme = lightColorScheme(
        primary = Color(0xFFB3261E), secondary = Color(0xFF5F6368),
        background = Color(0xFFF7F7F7), surface = Color.White
    )) {
        if (selectedVideo != null) {
            PlayerScreen(video = selectedVideo!!, onBack = {
                selectedVideo = null
                activity?.leavePlayerOrientation()
            })
        } else {
            Scaffold(
                containerColor = Color(0xFFF7F7F7),
                topBar = {
                    Column(Modifier.background(Color.White)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFFB3261E)), contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(27.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("Omini", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFF171717))
                                Text("ভিডিও খুঁজুন ও দেখুন", fontSize = 11.sp, color = Color.Gray)
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Default.Settings, "Settings", tint = Color(0xFF222222))
                            }
                        }
                        OutlinedTextField(
                            value = query, onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 5.dp),
                            placeholder = { Text("ভিডিও সার্চ করুন") }, singleLine = true,
                            shape = RoundedCornerShape(28.dp),
                            trailingIcon = { IconButton(onClick = { runSearch(query) }) { Icon(Icons.Default.Search, "Search") } },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { runSearch(query) })
                        )
                        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf("Learning", "News", "Science", "Technology").forEach { chip ->
                                AssistChip(onClick = { runSearch(chip) }, label = { Text(chip, maxLines = 1) })
                            }
                        }
                        Divider(color = Color(0xFFEAEAEA))
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(selected = selectedTab == "Home", onClick = { selectedTab = "Home"; if (videos.isEmpty()) scope.launch { loadVideos("popular", true) } }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                        NavigationBarItem(selected = selectedTab == "Saved", onClick = { selectedTab = "Saved" }, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text("Saved") })
                        NavigationBarItem(selected = selectedTab == "History", onClick = { selectedTab = "History" }, icon = { Icon(Icons.Default.History, null) }, label = { Text("History") })
                    }
                }
            ) { padding ->
                val visibleVideos = if (selectedTab == "Saved") videos.filter { savedIds.contains(it.id) } else videos
                Column(Modifier.padding(padding).fillMaxSize()) {
                    if (selectedTab == "History") {
                        Text("সাম্প্রতিক সার্চ", Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        recentSearches.forEach { term ->
                            ListItem(headlineContent = { Text(term) }, leadingContent = { Icon(Icons.Default.History, null) },
                                modifier = Modifier.clickable { runSearch(term) })
                        }
                        if (recentSearches.isEmpty()) Text("এখনো কোনো সার্চ নেই।", Modifier.padding(16.dp), color = Color.Gray)
                    } else {
                        if (selectedTab == "Saved") Text("সংরক্ষিত ভিডিও", Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFB3261E))
                        if (message.isNotBlank() && !loading && visibleVideos.isEmpty()) {
                            Column(Modifier.fillMaxWidth().padding(26.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.OndemandVideo, null, modifier = Modifier.size(46.dp), tint = Color.Gray)
                                Spacer(Modifier.height(10.dp)); Text(message, color = Color.DarkGray)
                                if (apiKey.isBlank()) Button(onClick = { showSettings = true }) { Text("Settings খুলুন") }
                                else OutlinedButton(onClick = { scope.launch { loadVideos(currentQuery, currentIsHome) } }) { Text("আবার চেষ্টা করুন") }
                            }
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                            items(visibleVideos, key = { it.id }) { video ->
                                VideoRow(video, savedIds.contains(video.id),
                                    onOpen = { selectedVideo = video; activity?.enterPlayerOrientation() },
                                    onSave = {
                                        savedIds = if (savedIds.contains(video.id)) savedIds - video.id else savedIds + video.id
                                        prefs.edit().putString(KEY_SAVED, savedIds.joinToString(",")).apply()
                                    })
                            }
                            if (selectedTab == "Home" && nextPageToken != null) {
                                item {
                                    OutlinedButton(
                                        onClick = { scope.launch { loadVideos(currentQuery, currentIsHome, true) } },
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        enabled = !loadingMore
                                    ) {
                                        if (loadingMore) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        else Text("আরও ফলাফল দেখুন")
                                    }
                                }
                            }
                            if (selectedTab == "Saved" && visibleVideos.isEmpty()) item { Text("এখনো কোনো ভিডিও সংরক্ষণ করা হয়নি।", Modifier.padding(20.dp), color = Color.Gray) }
                        }
                    }
                }
            }
        }

        if (showSettings) {
            var draft by remember(apiKey) { mutableStateOf(apiKey) }
            var aiDraft by remember(aiKey) { mutableStateOf(aiKey) }
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Omini Settings") },
                text = {
                    Column(Modifier.heightIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("API ও কনটেন্ট সেটিংস", fontWeight = FontWeight.Bold)
                        Text("YouTube Data API v3 Key", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("YouTube API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                        Text("AI API Key (ঐচ্ছিক; বর্তমানে AI ফিচার সংযুক্ত নয়)", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(value = aiDraft, onValueChange = { aiDraft = it }, modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("AI API key") }, singleLine = true, visualTransformation = PasswordVisualTransformation())
                        Divider()
                        Text("কনটেন্ট ফিল্টার", fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("গান ও মুভি ফিল্টার", fontWeight = FontWeight.SemiBold)
                                Text("সম্ভাব্য গান/মুভি ফলাফল লুকাবে; শতভাগ নির্ভুল নয়।", fontSize = 12.sp, color = Color.Gray)
                            }
                            Switch(checked = blockMusicMovies, onCheckedChange = {
                                blockMusicMovies = it
                                prefs.edit().putBoolean(KEY_FILTER, it).apply()
                                videos = emptyList()
                                nextPageToken = null
                                scope.launch { loadVideos(currentQuery, currentIsHome) }
                            })
                        }
                        Text("ভিডিও সার্চের ফলাফল YouTube API-এর কোটা ও উপলব্ধতার ওপর নির্ভর করে।", fontSize = 12.sp, color = Color.Gray)
                        Text("API key অ্যাপের ভেতরে পুরোপুরি গোপন থাকে না। Google Cloud-এ API restriction দিন।", fontSize = 12.sp, color = Color(0xFF8A4B00))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        apiKey = draft.trim(); aiKey = aiDraft.trim()
                        prefs.edit().putString(KEY_API, apiKey).putString(KEY_AI_API, aiKey).apply()
                        showSettings = false
                        if (apiKey.isNotBlank()) { videos = emptyList(); scope.launch { loadVideos("popular", true) } }
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Close") } }
            )
        }
    }
}

@Composable
fun VideoRow(video: VideoItem, isSaved: Boolean, onOpen: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 9.dp).background(Color.White)) {
        AsyncImage(model = video.thumbnail, contentDescription = video.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clickable(onClick = onOpen))
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(36.dp).clip(CircleShape).background(Color(0xFFEAEAEA)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.PlayArrow, null, tint = Color.DarkGray)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                Text(video.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color(0xFF171717))
                Spacer(Modifier.height(4.dp))
                Text(video.channel, fontSize = 12.sp, color = Color.Gray, maxLines = 1)
            }
            IconButton(onClick = onSave, modifier = Modifier.size(36.dp)) {
                Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Save", tint = Color.DarkGray)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(video: VideoItem, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF171717)).padding(6.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("Omini Player", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    setBackgroundColor(android.graphics.Color.BLACK)
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = true
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    webChromeClient = object : WebChromeClient() {
                        private var fullScreenView: View? = null
                        private var fullScreenCallback: CustomViewCallback? = null
                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            val host = (ctx as? Activity)?.window?.decorView as? FrameLayout
                            if (view == null || host == null || fullScreenView != null) {
                                callback?.onCustomViewHidden()
                                return
                            }
                            fullScreenView = view
                            fullScreenCallback = callback
                            host.addView(view, FrameLayout.LayoutParams(
                                FrameLayout.LayoutParams.MATCH_PARENT,
                                FrameLayout.LayoutParams.MATCH_PARENT
                            ))
                            view.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
                                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN)
                        }
                        override fun onHideCustomView() {
                            val host = (ctx as? Activity)?.window?.decorView as? FrameLayout
                            fullScreenView?.let { host?.removeView(it) }
                            fullScreenView = null
                            fullScreenCallback?.onCustomViewHidden()
                            fullScreenCallback = null
                        }
                    }
                    webViewClient = WebViewClient()
                    val html = """
                        <!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                        <style>html,body{margin:0;padding:0;background:#000;width:100%;height:100%;overflow:hidden}iframe{position:absolute;inset:0;width:100%;height:100%;border:0}</style></head>
                        <body><iframe src="https://www.youtube-nocookie.com/embed/${video.id}?playsinline=0&rel=0" title="YouTube video player" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share" referrerpolicy="strict-origin-when-cross-origin" allowfullscreen></iframe></body></html>
                    """.trimIndent()
                    loadDataWithBaseURL("https://www.youtube-nocookie.com/", html, "text/html", "UTF-8", null)
                }
            },
            modifier = Modifier.fillMaxWidth().weight(1f)
        )
        Text(video.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp, modifier = Modifier.padding(14.dp), maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(video.channel, color = Color.LightGray, modifier = Modifier.padding(horizontal = 14.dp))
        Spacer(Modifier.height(12.dp))
    }
}

private fun readStringSet(prefs: android.content.SharedPreferences, key: String): Set<String> =
    (prefs.getString(key, "") ?: "").split(",").filter { it.isNotBlank() }.toSet()
private fun readStringList(prefs: android.content.SharedPreferences, key: String): List<String> =
    (prefs.getString(key, "") ?: "").split("\n").filter { it.isNotBlank() }

object ContentFilter {
    private val musicTerms = listOf("official music video","official audio","lyric video","music video","full song","new song","song","songs","music","lyrics","album","remix","karaoke","concert","গান","গানের","সংগীত","সঙ্গীত","মিউজিক","লিরিক্স","অ্যালবাম","রিমিক্স")
    private val movieTerms = listOf("full movie","full film","movie trailer","official trailer","web series","feature film","short film","movie","movies","film","cinema","trailer","মুভি","সিনেমা","চলচ্চিত্র","ট্রেলার","ওয়েব সিরিজ","ওয়েব সিরিজ")
    private fun has(text: String, terms: List<String>): Boolean {
        val normalized = text.lowercase().replace(Regex("[^\\p{L}\\p{N}]+"), " ").trim()
        return terms.any { term -> (" $normalized ").contains(" ${term.lowercase()} ") }
    }
    fun isMusicOrMovie(video: VideoItem): Boolean =
        video.categoryId == "10" || video.categoryId == "30" ||
            has(video.title, musicTerms) || has(video.description, musicTerms) || has(video.tags.joinToString(" "), musicTerms) ||
            has(video.title, movieTerms) || has(video.description, movieTerms) || has(video.tags.joinToString(" "), movieTerms)
}

object YouTubeApi {
    fun search(apiKey: String, query: String, home: Boolean, pageToken: String? = null): SearchPage {
        val q = URLEncoder.encode(query, "UTF-8")
        val order = if (home) "viewCount" else "relevance"
        val token = pageToken?.let { "&pageToken=${URLEncoder.encode(it, "UTF-8")}" } ?: ""
        val searchUrl = URL("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=50&safeSearch=moderate&order=$order&q=$q$token&key=${URLEncoder.encode(apiKey, "UTF-8")}")
        val searchJson = getJson(searchUrl)
        val items = searchJson.optJSONArray("items") ?: return SearchPage(emptyList(), null)
        val basic = mutableListOf<VideoItem>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val id = item.getJSONObject("id").optString("videoId")
            if (id.isBlank()) continue
            val snippet = item.getJSONObject("snippet")
            val thumbs = snippet.optJSONObject("thumbnails")
            val thumb = thumbs?.optJSONObject("high")?.optString("url")
                ?: thumbs?.optJSONObject("medium")?.optString("url")
                ?: thumbs?.optJSONObject("default")?.optString("url") ?: ""
            basic.add(VideoItem(id, snippet.optString("title"), snippet.optString("channelTitle"), thumb,
                snippet.optString("publishedAt"), snippet.optString("description")))
        }
        if (basic.isEmpty()) return SearchPage(emptyList(), searchJson.optString("nextPageToken").takeIf { it.isNotBlank() })
        val ids = basic.joinToString(",") { it.id }
        val detailUrl = URL("https://www.googleapis.com/youtube/v3/videos?part=snippet&id=${URLEncoder.encode(ids, "UTF-8")}&key=${URLEncoder.encode(apiKey, "UTF-8")}")
        val details = getJson(detailUrl).optJSONArray("items")
        val detailMap = HashMap<String, VideoItem>()
        if (details != null) for (i in 0 until details.length()) {
            val item = details.getJSONObject(i); val snippet = item.getJSONObject("snippet")
            val tags = mutableListOf<String>(); val tagArray = snippet.optJSONArray("tags")
            if (tagArray != null) for (j in 0 until tagArray.length()) tags.add(tagArray.optString(j))
            val id = item.optString("id")
            detailMap[id] = VideoItem(id, snippet.optString("title"), snippet.optString("channelTitle"), "",
                description = snippet.optString("description"), tags = tags, categoryId = snippet.optString("categoryId"))
        }
        val enriched = basic.map { base ->
            val detail = detailMap[base.id]
            if (detail == null) base else base.copy(description = detail.description, tags = detail.tags, categoryId = detail.categoryId)
        }
        return SearchPage(enriched, searchJson.optString("nextPageToken").takeIf { it.isNotBlank() })
    }

    private fun getJson(url: URL): JSONObject {
        val connection = (url.openConnection() as HttpURLConnection).apply { requestMethod = "GET"; connectTimeout = 20000; readTimeout = 20000 }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val reason = try { JSONObject(body).getJSONObject("error").getString("message") } catch (_: Exception) { "HTTP $code" }
                throw IllegalStateException(reason)
            }
            return JSONObject(body)
        } finally { connection.disconnect() }
    }
}
