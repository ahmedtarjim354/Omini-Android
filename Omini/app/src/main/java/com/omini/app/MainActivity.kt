package com.omini.app

import android.annotation.SuppressLint
import android.content.Context
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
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
private const val KEY_SAVED = "saved_video_ids"
private const val KEY_SEARCHES = "recent_searches"

data class VideoItem(
    val id: String,
    val title: String,
    val channel: String,
    val thumbnail: String,
    val publishedAt: String = "",
    val description: String = "",
    val tags: List<String> = emptyList(),
    val categoryId: String = ""
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { OminiApp() }
    }
}

@Composable
fun OminiApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    var apiKey by remember { mutableStateOf(prefs.getString(KEY_API, "") ?: "") }
    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
    var savedIds by remember { mutableStateOf(readStringSet(prefs, KEY_SAVED)) }
    var recentSearches by remember { mutableStateOf(readStringList(prefs, KEY_SEARCHES)) }
    var selectedTab by remember { mutableStateOf("Home") }
    var loading by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("Add your YouTube Data API key in Settings to load videos.") }
    var showSettings by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var blockMusicMovies by remember { mutableStateOf(prefs.getBoolean("block_music_movies", true)) }
    var selectedVideo by remember { mutableStateOf<VideoItem?>(null) }

    suspend fun loadVideos(searchTerm: String, isHome: Boolean = false) {
        if (apiKey.isBlank()) {
            message = "প্রথমে Settings থেকে YouTube Data API key যোগ করুন।"
            videos = emptyList()
            return
        }
        loading = true
        message = ""
        try {
            val result = withContext(Dispatchers.IO) { YouTubeApi.search(apiKey.trim(), searchTerm, isHome) }
            videos = if (blockMusicMovies) result.filterNot { ContentFilter.isMusicOrMovie(it) } else result
            if (videos.isEmpty()) message = "এই ফিল্টারে কোনো ভিডিও পাওয়া যায়নি। অন্য শব্দ দিয়ে সার্চ করুন।"
        } catch (e: Exception) {
            message = "ভিডিও লোড করা যায়নি: ${e.message ?: "Network/API error"}"
            videos = emptyList()
        } finally {
            loading = false
        }
    }

    LaunchedEffect(apiKey) {
        if (apiKey.isNotBlank() && videos.isEmpty()) loadVideos("popular", true)
    }

    BackHandler(enabled = selectedVideo != null) { selectedVideo = null }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Color(0xFFCC0000),
            secondary = Color(0xFF606060),
            background = Color(0xFFF8F8F8),
            surface = Color.White
        )
    ) {
        if (selectedVideo != null) {
            PlayerScreen(video = selectedVideo!!, onBack = { selectedVideo = null })
        } else {
            Scaffold(
                containerColor = Color(0xFFF8F8F8),
                topBar = {
                    Column(Modifier.background(Color.White)) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFFCC0000)),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Default.PlayArrow, null, tint = Color.White, modifier = Modifier.size(25.dp)) }
                            Spacer(Modifier.width(9.dp))
                            Text("Omini", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color(0xFF171717))
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { showSearch = !showSearch; selectedTab = "Home" }) {
                                Icon(Icons.Default.Search, "Search", tint = Color(0xFF222222))
                            }
                            IconButton(onClick = { showSettings = true }) {
                                Icon(Icons.Default.Settings, "Settings", tint = Color(0xFF222222))
                            }
                        }
                        if (showSearch) {
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                                placeholder = { Text("Search videos on YouTube") },
                                singleLine = true,
                                shape = RoundedCornerShape(28.dp),
                                trailingIcon = {
                                    IconButton(onClick = {
                                        val term = query.trim()
                                        if (term.isNotEmpty()) {
                                            recentSearches = (listOf(term) + recentSearches.filterNot { it.equals(term, true) }).take(8)
                                            prefs.edit().putString(KEY_SEARCHES, recentSearches.joinToString("\n")).apply()
                                            selectedTab = "Home"
                                            scope.launch { loadVideos(term) }
                                        }
                                    }) { Icon(Icons.Default.Search, "Run search") }
                                },
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(onSearch = {
                                    val term = query.trim()
                                    if (term.isNotEmpty()) {
                                        recentSearches = (listOf(term) + recentSearches.filterNot { it.equals(term, true) }).take(8)
                                        prefs.edit().putString(KEY_SEARCHES, recentSearches.joinToString("\n")).apply()
                                        scope.launch { loadVideos(term) }
                                    }
                                })
                            )
                        }
                        Row(Modifier.fillMaxWidth().padding(start = 12.dp, bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("For you", "Gaming", "Learning", "News", "Science").forEach { chip ->
                                AssistChip(
                                    onClick = {
                                        query = chip
                                        selectedTab = "Home"
                                        scope.launch { loadVideos(chip) }
                                    },
                                    label = { Text(chip, maxLines = 1) },
                                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFFF0F0F0))
                                )
                            }
                        }
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.FilterAlt, contentDescription = null, tint = Color.DarkGray)
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f)) {
                                Text("গান ও মুভি ফিল্টার", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                Text("গান/মুভি ধরনের ভিডিও লুকানোর চেষ্টা করবে", fontSize = 11.sp, color = Color.Gray)
                            }
                            Switch(
                                checked = blockMusicMovies,
                                onCheckedChange = {
                                    blockMusicMovies = it
                                    prefs.edit().putBoolean("block_music_movies", it).apply()
                                    if (videos.isNotEmpty() && it) videos = videos.filterNot { v -> ContentFilter.isMusicOrMovie(v) }
                                    else if (apiKey.isNotBlank()) scope.launch { loadVideos(if (query.isBlank()) "popular" else query, query.isBlank()) }
                                }
                            )
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Color.White) {
                        NavigationBarItem(selected = selectedTab == "Home", onClick = { selectedTab = "Home"; if (videos.isEmpty()) scope.launch { loadVideos("popular", true) } }, icon = { Icon(Icons.Default.Home, null) }, label = { Text("Home") })
                        NavigationBarItem(selected = selectedTab == "Saved", onClick = { selectedTab = "Saved" }, icon = { Icon(Icons.Default.Bookmark, null) }, label = { Text("Saved") })
                        NavigationBarItem(selected = selectedTab == "History", onClick = { selectedTab = "History" }, icon = { Icon(Icons.Default.History, null) }, label = { Text("Search history") })
                    }
                }
            ) { padding ->
                val visibleVideos = when (selectedTab) {
                    "Saved" -> videos.filter { savedIds.contains(it.id) }
                    else -> videos
                }
                Column(Modifier.padding(padding).fillMaxSize()) {
                    if (selectedTab == "History") {
                        Text("Recent searches", Modifier.padding(16.dp), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        recentSearches.forEach { term ->
                            ListItem(
                                headlineContent = { Text(term) },
                                leadingContent = { Icon(Icons.Default.History, null) },
                                trailingContent = { Icon(Icons.Default.ArrowForward, null) },
                                modifier = Modifier.clickable { query = term; selectedTab = "Home"; scope.launch { loadVideos(term) } }
                            )
                        }
                        if (recentSearches.isEmpty()) Text("এখনো কোনো সার্চ নেই।", Modifier.padding(16.dp), color = Color.Gray)
                    } else {
                        if (selectedTab == "Saved") Text("Saved videos", Modifier.padding(start = 16.dp, top = 14.dp, bottom = 4.dp), fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Color(0xFFCC0000))
                        if (message.isNotBlank() && !loading) {
                            Column(Modifier.fillMaxWidth().padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.OndemandVideo, null, modifier = Modifier.size(48.dp), tint = Color.Gray)
                                Spacer(Modifier.height(10.dp))
                                Text(message, color = Color.DarkGray)
                                if (apiKey.isBlank()) {
                                    Spacer(Modifier.height(12.dp))
                                    Button(onClick = { showSettings = true }) { Text("Open Settings") }
                                } else {
                                    Spacer(Modifier.height(12.dp))
                                    OutlinedButton(onClick = { scope.launch { loadVideos("popular", true) } }) { Text("Try again") }
                                }
                            }
                        }
                        if (selectedTab == "Saved" && visibleVideos.isEmpty() && message.isBlank()) {
                            Text("ভিডিও সংরক্ষণ করতে ভিডিওর পাশে বুকমার্ক আইকনে চাপ দিন।", Modifier.padding(20.dp), color = Color.Gray)
                        }
                        LazyColumn(contentPadding = PaddingValues(bottom = 12.dp)) {
                            items(visibleVideos, key = { it.id }) { video ->
                                VideoRow(
                                    video = video,
                                    isSaved = savedIds.contains(video.id),
                                    onOpen = { selectedVideo = video },
                                    onSave = {
                                        savedIds = if (savedIds.contains(video.id)) savedIds - video.id else savedIds + video.id
                                        prefs.edit().putString(KEY_SAVED, savedIds.joinToString(",")).apply()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showSettings) {
            var draft by remember(apiKey) { mutableStateOf(apiKey) }
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("Omini Settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("YouTube Data API v3 key", fontWeight = FontWeight.SemiBold)
                        OutlinedTextField(
                            value = draft,
                            onValueChange = { draft = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Paste your API key") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                        Text("API key এই ডিভাইসের অ্যাপে সংরক্ষিত হবে। Google Cloud Console-এ YouTube Data API v3 চালু করে key তৈরি করুন।", fontSize = 12.sp, color = Color.Gray)
                        Text("Privacy: API key client app-এ পুরোপুরি গোপন রাখা যায় না। Google Cloud-এ API restriction ব্যবহার করুন।", fontSize = 12.sp, color = Color(0xFF8A4B00))
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        apiKey = draft.trim()
                        prefs.edit().putString(KEY_API, apiKey).apply()
                        showSettings = false
                        videos = emptyList()
                        message = if (apiKey.isBlank()) "API key সরানো হয়েছে।" else "লোড হচ্ছে..."
                        if (apiKey.isNotBlank()) scope.launch { loadVideos("popular", true) }
                    }) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { draft = ""; apiKey = ""; prefs.edit().remove(KEY_API).apply(); showSettings = false; videos = emptyList(); message = "API key সরানো হয়েছে।" }) { Text("Remove key") }
                }
            )
        }
    }
}

@Composable
fun VideoRow(video: VideoItem, isSaved: Boolean, onOpen: () -> Unit, onSave: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(Color.White)) {
        AsyncImage(
            model = video.thumbnail,
            contentDescription = video.title,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f).clickable(onClick = onOpen)
        )
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.Top) {
            Box(Modifier.size(38.dp).clip(CircleShape).background(Color(0xFFE7E7E7)), contentAlignment = Alignment.Center) {
                Icon(Icons.Default.Person, null, tint = Color.DarkGray)
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onOpen)) {
                Text(video.title, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, color = Color(0xFF171717))
                Spacer(Modifier.height(4.dp))
                Text(video.channel, fontSize = 12.sp, color = Color.Gray, maxLines = 1)
            }
            IconButton(onClick = onSave, modifier = Modifier.size(34.dp)) {
                Icon(if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, "Save video", tint = Color.DarkGray)
            }
            IconButton(onClick = onOpen, modifier = Modifier.size(34.dp)) {
                Icon(Icons.Default.MoreVert, "Open video", tint = Color.DarkGray)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(video: VideoItem, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF171717)).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("Omini Player", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    webChromeClient = WebChromeClient()
                    webViewClient = WebViewClient()
                    val html = """
                        <!doctype html><html><head><meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1">
                        <style>html,body{margin:0;padding:0;background:#000;width:100%;height:100%;overflow:hidden}#player{width:100%;height:100%}</style></head>
                        <body><div id="player"></div><script>
                        var tag=document.createElement('script');tag.src='https://www.youtube.com/iframe_api';
                        document.head.appendChild(tag);
                        var player;
                        function onYouTubeIframeAPIReady(){player=new YT.Player('player',{height:'100%',width:'100%',videoId:'${video.id}',playerVars:{playsinline:1,rel:0},events:{'onReady':function(e){e.target.playVideo();}}});}
                        </script></body></html>
                    """.trimIndent()
                    loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
                }
            },
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
        )
        Text(video.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.padding(16.dp))
        Text(video.channel, color = Color.LightGray, modifier = Modifier.padding(horizontal = 16.dp))
        Spacer(Modifier.height(10.dp))
        Text("ভিডিওটি YouTube-এর অনুমোদিত Embedded Player-এর মাধ্যমে চলছে।", color = Color.LightGray, fontSize = 12.sp, modifier = Modifier.padding(16.dp))
    }
}

private fun readStringSet(prefs: android.content.SharedPreferences, key: String): Set<String> {
    return (prefs.getString(key, "") ?: "").split(",").filter { it.isNotBlank() }.toSet()
}
private fun readStringList(prefs: android.content.SharedPreferences, key: String): List<String> {
    return (prefs.getString(key, "") ?: "").split("\n").filter { it.isNotBlank() }
}

object ContentFilter {
    // Multi-signal heuristic: YouTube category, title, description, tags, channel.
    // YouTube does not expose a perfect universal music/movie classifier.
    private val strongMusic = listOf(
        "official music video", "official audio", "official lyric video",
        "lyric video", "lyrics video", "music video", "full song",
        "new song", "latest song", "audio jukebox", "song jukebox",
        "music album", "full album", "complete album", "live concert",
        "karaoke", "cover song", "remix song",
        "গানের ভিডিও", "অফিশিয়াল গান", "অফিসিয়াল গান", "নতুন গান",
        "সম্পূর্ণ গান", "গান শুনুন", "গানের অ্যালবাম", "মিউজিক ভিডিও",
        "লিরিক ভিডিও", "লিরিক্স ভিডিও"
    )
    private val strongMovie = listOf(
        "full movie", "full film", "watch full movie", "complete movie",
        "movie in hindi", "movie in bangla", "new released movie",
        "official trailer", "movie trailer", "teaser trailer",
        "feature film", "short film", "film premiere", "web series",
        "full episode", "সম্পূর্ণ সিনেমা", "পুরো সিনেমা", "বাংলা সিনেমা",
        "হিন্দি সিনেমা", "মুভি দেখুন", "ফুল মুভি", "সিনেমার ট্রেলার",
        "চলচ্চিত্র", "পূর্ণাঙ্গ নাটক"
    )
    private val musicTerms = listOf(
        "song", "songs", "singer", "singers", "music video", "music",
        "lyrics", "lyric", "audio song", "album", "soundtrack", "dj mix",
        "remix", "karaoke", "concert", "band", "vocal", "instrumental",
        "গান", "গানের", "গায়ক", "গায়িকা", "সংগীত", "সঙ্গীত", "মিউজিক",
        "লিরিক্স", "অ্যালবাম", "সাউন্ডট্র্যাক", "রিমিক্স", "কনসার্ট"
    )
    private val movieTerms = listOf(
        "movie", "movies", "film", "cinema", "trailer", "teaser",
        "web series", "feature film", "short film", "full episode",
        "মুভি", "সিনেমা", "চলচ্চিত্র", "ট্রেলার", "ওয়েব সিরিজ", "ওয়েব সিরিজ"
    )
    private val informationalTerms = listOf(
        "news", "breaking news", "report", "explained", "documentary",
        "lecture", "tutorial", "how to", "education", "science",
        "technology", "islamic", "quran", "hadith", "খবর", "সংবাদ",
        "শিক্ষা", "বিজ্ঞান", "প্রযুক্তি", "ইসলামিক", "কুরআন", "হাদিস",
        "ব্যাখ্যা", "বিশ্লেষণ", "প্রতিবেদন", "তথ্যচিত্র"
    )

    private fun normalized(value: String): String =
        value.lowercase()
            .replace(Regex("[\\u200B-\\u200D\\uFEFF]"), "")
            .replace(Regex("[^\\p{L}\\p{N}]+"), " ")
            .trim()

    private fun containsAny(text: String, terms: List<String>): Boolean {
        val haystack = " ${normalized(text)} "
        return terms.any { term ->
            val needle = normalized(term)
            needle.isNotBlank() && haystack.contains(" $needle ")
        }
    }

    fun isMusicOrMovie(video: VideoItem): Boolean {
        // YouTube standard category IDs: Music=10, Movies=30.
        if (video.categoryId == "10" || video.categoryId == "30") return true

        val title = normalized(video.title)
        val description = normalized(video.description)
        val channel = normalized(video.channel)
        val tags = normalized(video.tags.joinToString(" "))

        if (containsAny(title, strongMusic) || containsAny(title, strongMovie)) return true

        var musicScore = 0
        var movieScore = 0
        if (containsAny(title, musicTerms)) musicScore += 3
        if (containsAny(description, musicTerms)) musicScore += 1
        if (containsAny(tags, musicTerms)) musicScore += 2
        if (containsAny(channel, listOf("music", "songs", "records", "গান", "মিউজিক"))) musicScore += 2

        if (containsAny(title, movieTerms)) movieScore += 3
        if (containsAny(description, movieTerms)) movieScore += 1
        if (containsAny(tags, movieTerms)) movieScore += 2
        if (containsAny(channel, listOf("movies", "films", "cinema", "মুভি", "সিনেমা"))) movieScore += 2

        val informational = containsAny(title, informationalTerms) ||
            containsAny(description, informationalTerms)
        if (informational) {
            musicScore -= 1
            movieScore -= 1
        }
        return musicScore >= 4 || movieScore >= 4
    }
}

object YouTubeApi {
    fun search(apiKey: String, query: String, home: Boolean): List<VideoItem> {
        val q = URLEncoder.encode(query, "UTF-8")
        val order = if (home) "viewCount" else "relevance"
        val searchUrl = URL(
            "https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=50" +
                "&safeSearch=moderate&order=$order&q=$q&key=${URLEncoder.encode(apiKey, "UTF-8")}"
        )
        val searchJson = getJson(searchUrl)
        val items = searchJson.optJSONArray("items") ?: return emptyList()
        val basic = mutableListOf<VideoItem>()
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            val id = item.getJSONObject("id").optString("videoId")
            if (id.isBlank()) continue
            val snippet = item.getJSONObject("snippet")
            val thumbs = snippet.getJSONObject("thumbnails")
            val thumb = thumbs.optJSONObject("high")?.optString("url")
                ?: thumbs.optJSONObject("medium")?.optString("url")
                ?: thumbs.optJSONObject("default")?.optString("url") ?: ""
            basic.add(
                VideoItem(
                    id = id,
                    title = snippet.optString("title"),
                    channel = snippet.optString("channelTitle"),
                    thumbnail = thumb,
                    publishedAt = snippet.optString("publishedAt"),
                    description = snippet.optString("description")
                )
            )
        }
        if (basic.isEmpty()) return emptyList()

        // Enrich search results with official category IDs and tags.
        val ids = basic.joinToString(",") { it.id }
        val detailUrl = URL(
            "https://www.googleapis.com/youtube/v3/videos?part=snippet&id=" +
                URLEncoder.encode(ids, "UTF-8") +
                "&key=${URLEncoder.encode(apiKey, "UTF-8")}"
        )
        val details = getJson(detailUrl).optJSONArray("items") ?: return basic
        val detailMap = HashMap<String, VideoItem>()
        for (i in 0 until details.length()) {
            val item = details.getJSONObject(i)
            val snippet = item.getJSONObject("snippet")
            val tagArray = snippet.optJSONArray("tags")
            val tags = mutableListOf<String>()
            if (tagArray != null) {
                for (j in 0 until tagArray.length()) tags.add(tagArray.optString(j))
            }
            val id = item.optString("id")
            detailMap[id] = VideoItem(
                id = id,
                title = snippet.optString("title"),
                channel = snippet.optString("channelTitle"),
                thumbnail = "",
                description = snippet.optString("description"),
                tags = tags,
                categoryId = snippet.optString("categoryId")
            )
        }
        return basic.map { base ->
            val detail = detailMap[base.id]
            if (detail == null) base else base.copy(
                description = detail.description,
                tags = detail.tags,
                categoryId = detail.categoryId
            )
        }
    }

    private fun getJson(url: URL): JSONObject {
        val connection = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 20000
            readTimeout = 20000
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val reason = try {
                    JSONObject(body).getJSONObject("error").getString("message")
                } catch (_: Exception) {
                    "HTTP $code"
                }
                throw IllegalStateException(reason)
            }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
