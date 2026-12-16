package com.omini.app

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.FrameLayout
import android.webkit.*
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.BackHandler
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private const val PREFS = "omini_preferences"
private const val K_YT = "youtube_key"
private const val K_GEM = "gemini_key"
private const val K_LOCK_HASH = "settings_password_hash"
private const val K_LOCK_SALT = "settings_password_salt"
private const val K_BIO = "settings_biometric"
private const val K_MUSIC = "filter_music"
private const val K_MOVIE = "filter_movies"
private const val K_NONEDU = "filter_non_educational_shorts"
private const val K_DRAMA = "allow_bangla_drama"
private const val K_CUSTOM = "custom_filter_rules"
private const val K_AI = "ai_filter_enabled"
private const val K_SAVED = "saved_ids"

data class VideoItem(
    val id: String, val title: String, val channel: String, val thumbnail: String,
    val description: String = "", val tags: List<String> = emptyList(),
    val categoryId: String = "", val publishedAt: String = ""
)
data class SearchPage(val videos: List<VideoItem>, val next: String?)

class MainActivity : FragmentActivity() {
    fun enterPlayer() { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE }
    fun leavePlayer() { requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    fun authenticateDevice(onSuccess: () -> Unit, onFailure: (String) -> Unit) {
        val manager = BiometricManager.from(this)
        val authenticators = BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL
        if (manager.canAuthenticate(authenticators) != BiometricManager.BIOMETRIC_SUCCESS) {
            onFailure("ফোনে ফিঙ্গারপ্রিন্ট বা Screen Lock সেট করা নেই।")
            return
        }
        val prompt = BiometricPrompt(this, ContextCompat.getMainExecutor(this),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onFailure(errString.toString()) }
            })
        prompt.authenticate(BiometricPrompt.PromptInfo.Builder()
            .setTitle("Omini Settings আনলক")
            .setSubtitle("ফিঙ্গারপ্রিন্ট অথবা ফোনের Screen Lock ব্যবহার করুন")
            .setAllowedAuthenticators(authenticators).build())
    }
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { OminiApp() } }
}

@Composable
fun OminiApp() {
    val ctx = LocalContext.current
    val activity = ctx as? MainActivity
    val prefs = remember { ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    var ytKey by remember { mutableStateOf(prefs.getString(K_YT, "") ?: "") }
    var gemKey by remember { mutableStateOf(prefs.getString(K_GEM, "") ?: "") }
    var query by remember { mutableStateOf("") }
    var videos by remember { mutableStateOf(listOf<VideoItem>()) }
    var next by remember { mutableStateOf<String?>(null) }
    var activeQuery by remember { mutableStateOf("science technology education") }
    var loading by remember { mutableStateOf(false) }
    var loadingMore by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("Settings থেকে YouTube API key দিন।") }
    var selected by remember { mutableStateOf<VideoItem?>(null) }
    var tab by remember { mutableStateOf("Home") }
    var settingsOpen by remember { mutableStateOf(false) }
    var settingsGate by remember { mutableStateOf(false) }
    var gateText by remember { mutableStateOf("") }
    var gateError by remember { mutableStateOf("") }
    var firstSetup by remember { mutableStateOf(prefs.getString(K_LOCK_HASH, null) == null) }
    var saved by remember { mutableStateOf(prefs.getString(K_SAVED, "")!!.split(",").filter { it.isNotBlank() }.toSet()) }
    var aiEnabled by remember { mutableStateOf(prefs.getBoolean(K_AI, true)) }
    var blockMusic by remember { mutableStateOf(prefs.getBoolean(K_MUSIC, true)) }
    var blockMovies by remember { mutableStateOf(prefs.getBoolean(K_MOVIE, true)) }
    var blockNonEdu by remember { mutableStateOf(prefs.getBoolean(K_NONEDU, true)) }
    var allowDrama by remember { mutableStateOf(prefs.getBoolean(K_DRAMA, true)) }
    var customRules by remember { mutableStateOf(prefs.getString(K_CUSTOM, "") ?: "") }
    var showSetupPassword by remember { mutableStateOf(false) }

    suspend fun load(term: String, pageToken: String? = null) {
        if (ytKey.isBlank()) { error = "প্রথমে Settings-এ YouTube Data API key যোগ করুন।"; return }
        if (loading || loadingMore) return
        if (pageToken == null) loading = true else loadingMore = true
        try {
            val page = withContext(Dispatchers.IO) { YouTubeApi.search(ytKey, term, pageToken) }
            val candidates = if (aiEnabled && gemKey.isNotBlank()) {
                withContext(Dispatchers.IO) { page.videos.map { v -> GeminiFilter.inspect(gemKey, v, blockMusic, blockMovies, blockNonEdu, allowDrama, customRules) } }
            } else page.videos.map { v -> v to ContentFilter.allow(v, blockMusic, blockMovies, blockNonEdu, allowDrama) }
            val accepted = candidates.filter { it.second }.map { it.first }
            videos = if (pageToken == null) accepted.distinctBy { it.id } else (videos + accepted).distinctBy { it.id }
            next = page.next
            activeQuery = term
            error = if (videos.isEmpty()) "এই পেজে অনুমোদিত ভিডিও পাওয়া যায়নি। আরও ফলাফল লোড করুন বা সার্চ বদলান।" else ""
        } catch (e: Exception) {
            error = "ভিডিও লোড হয়নি: ${e.message ?: "Network/API error"}"
        } finally { loading = false; loadingMore = false }
    }
    fun requestSettings() {
        gateText = ""; gateError = ""
        if (prefs.getString(K_LOCK_HASH, null) == null) showSetupPassword = true
        else settingsGate = true
    }
    LaunchedEffect(ytKey) { if (ytKey.isNotBlank() && videos.isEmpty()) load("science technology education") }
    BackHandler(selected != null) { selected = null; activity?.leavePlayer() }

    MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFF3985FF), background = Color(0xFF101114), surface = Color(0xFF191B20))) {
        if (selected != null) {
            PlayerScreen(selected!!, onBack = { selected = null; activity?.leavePlayer() })
        } else {
            Scaffold(
                containerColor = Color(0xFF101114),
                topBar = {
                    Column(Modifier.background(Color(0xFF101114))) {
                        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color(0xFF276EF1)), contentAlignment = Alignment.Center) { Icon(Icons.Default.PlayArrow, null, tint = Color.White) }
                            Spacer(Modifier.width(10.dp))
                            Column { Text("Omini", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.White); Text("Discover • Learn • Explore", fontSize = 11.sp, color = Color.LightGray) }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { requestSettings() }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
                        }
                        OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth().padding(horizontal = 12.dp), placeholder = { Text("ভিডিও সার্চ করুন") }, singleLine = true,
                            trailingIcon = { IconButton(onClick = { if (query.isNotBlank()) { videos = emptyList(); next = null; scope.launch { load(query.trim()) } } }) { Icon(Icons.Default.Search, null) } })
                        Row(Modifier.fillMaxWidth().padding(8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("All", "Education", "Technology", "Science", "Drone", "Nature").forEach { c ->
                                FilterChip(selected = false, onClick = { videos = emptyList(); next = null; scope.launch { load(if (c == "All") "educational technology science" else c) } }, label = { Text(c) })
                            }
                        }
                    }
                },
                bottomBar = {
                    NavigationBar(containerColor = Color(0xFF191B20)) {
                        listOf("Home", "Saved").forEach { name ->
                            NavigationBarItem(selected = tab == name, onClick = { tab = name }, icon = { Icon(if (name == "Home") Icons.Default.Home else Icons.Default.Bookmark, null) }, label = { Text(name) })
                        }
                    }
                }
            ) { padding ->
                val shown = if (tab == "Saved") videos.filter { saved.contains(it.id) } else videos
                Column(Modifier.padding(padding).fillMaxSize()) {
                    if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
                    if (error.isNotBlank() && shown.isEmpty()) Text(error, Modifier.padding(18.dp), color = Color.LightGray)
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 14.dp)) {
                        items(shown, key = { it.id }) { v ->
                            Column(Modifier.fillMaxWidth().padding(bottom = 10.dp).background(Color(0xFF191B20))) {
                                AsyncImage(v.thumbnail, v.title, Modifier.fillMaxWidth().aspectRatio(16f / 9f).clickable { selected = v; activity?.enterPlayer() })
                                Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Default.PlayCircle, null, tint = Color(0xFF3985FF), modifier = Modifier.size(34.dp))
                                    Spacer(Modifier.width(10.dp))
                                    Column(Modifier.weight(1f).clickable { selected = v; activity?.enterPlayer() }) {
                                        Text(v.title, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                        Text(v.channel, color = Color.LightGray, fontSize = 12.sp)
                                    }
                                    IconButton(onClick = { saved = if (saved.contains(v.id)) saved - v.id else saved + v.id; prefs.edit().putString(K_SAVED, saved.joinToString(",")).apply() }) {
                                        Icon(if (saved.contains(v.id)) Icons.Default.Bookmark else Icons.Default.BookmarkBorder, null, tint = Color.White)
                                    }
                                }
                            }
                        }
                        if (tab == "Home" && next != null) item {
                            Button(onClick = { scope.launch { load(activeQuery, next) } }, enabled = !loadingMore, modifier = Modifier.fillMaxWidth().padding(14.dp)) {
                                if (loadingMore) CircularProgressIndicator(Modifier.size(18.dp)) else Text("আরও ভিডিও লোড করুন")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSetupPassword) {
        var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
        AlertDialog(onDismissRequest = { showSetupPassword = false }, title = { Text("Settings পাসওয়ার্ড তৈরি করুন") },
            text = { Column { Text("কমপক্ষে ৬ অক্ষরের পাসওয়ার্ড দিন। ভুলে গেলে ফোনের Screen Lock দিয়ে রিসেট করা যাবে।"); OutlinedTextField(p1, { p1 = it }, label = { Text("নতুন পাসওয়ার্ড") }, visualTransformation = PasswordVisualTransformation()); OutlinedTextField(p2, { p2 = it }, label = { Text("আবার লিখুন") }, visualTransformation = PasswordVisualTransformation()); if (gateError.isNotBlank()) Text(gateError, color = Color.Red) } },
            confirmButton = { TextButton(onClick = { if (p1.length < 6 || p1 != p2) gateError = "দুটি পাসওয়ার্ড মিলতে হবে এবং কমপক্ষে ৬ অক্ষর হতে হবে।" else { val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }; prefs.edit().putString(K_LOCK_SALT, Base64.encodeToString(salt, Base64.NO_WRAP)).putString(K_LOCK_HASH, Passwords.hash(p1, salt)).putBoolean(K_BIO, true).apply(); firstSetup = false; showSetupPassword = false; settingsOpen = true } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showSetupPassword = false }) { Text("Cancel") } })
    }
    if (settingsGate) {
        AlertDialog(onDismissRequest = { settingsGate = false }, title = { Text("Settings আনলক") },
            text = { Column { OutlinedTextField(gateText, { gateText = it }, label = { Text("পাসওয়ার্ড") }, visualTransformation = PasswordVisualTransformation()); if (gateError.isNotBlank()) Text(gateError, color = Color.Red); TextButton(onClick = { activity?.authenticateDevice({ settingsGate = false; settingsOpen = true }, { gateError = it }) }) { Text("ফিঙ্গারপ্রিন্ট / ফোনের Screen Lock") }; TextButton(onClick = { activity?.authenticateDevice({ showSetupPassword = true; settingsGate = false }, { gateError = "রিসেটের জন্য ফোনের Screen Lock যাচাই প্রয়োজন: $it" }) }) { Text("পাসওয়ার্ড ভুলে গেছি? রিসেট করুন") } } },
            confirmButton = { TextButton(onClick = { val salt = try { Base64.decode(prefs.getString(K_LOCK_SALT, "") ?: "", Base64.DEFAULT) } catch (_: Exception) { byteArrayOf() }; if (Passwords.hash(gateText, salt) == prefs.getString(K_LOCK_HASH, null)) { settingsGate = false; settingsOpen = true } else gateError = "পাসওয়ার্ড সঠিক নয়।" }) { Text("Unlock") } },
            dismissButton = { TextButton(onClick = { settingsGate = false }) { Text("Cancel") } })
    }
    if (settingsOpen) {
        var ytd by remember(ytKey) { mutableStateOf(ytKey) }; var gemd by remember(gemKey) { mutableStateOf(gemKey) }
        AlertDialog(onDismissRequest = { settingsOpen = false }, title = { Text("Omini Settings") },
            text = { Column(Modifier.heightIn(max = 560.dp)) {
                androidx.compose.foundation.rememberScrollState().let { state ->
                    Column(Modifier.fillMaxWidth().verticalScroll(state), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("API Keys", fontWeight = FontWeight.Bold)
                        OutlinedTextField(ytd, { ytd = it }, label = { Text("YouTube Data API v3 Key") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(gemd, { gemd = it }, label = { Text("Gemini API Key") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                        Text("Gemini ভিডিওর শিরোনাম, বিবরণ, ট্যাগ ও থাম্বনেইল বিশ্লেষণ করবে। পূর্ণ ভিডিওর প্রতিটি ফ্রেম সবসময় বিশ্লেষণ করা হয় না।", fontSize = 12.sp, color = Color.Gray)
                        Divider(); Text("AI ও কনটেন্ট ফিল্টার", fontWeight = FontWeight.Bold)
                        SettingSwitch("Gemini AI Filter চালু", aiEnabled) { aiEnabled = it; prefs.edit().putBoolean(K_AI, it).apply() }
                        SettingSwitch("সব ধরনের গান বাদ", blockMusic) { blockMusic = it; prefs.edit().putBoolean(K_MUSIC, it).apply() }
                        SettingSwitch("সব দেশের মুভি/সিনেমা বাদ", blockMovies) { blockMovies = it; prefs.edit().putBoolean(K_MOVIE, it).apply() }
                        SettingSwitch("অশিক্ষামূলক Shorts/Reels বাদ", blockNonEdu) { blockNonEdu = it; prefs.edit().putBoolean(K_NONEDU, it).apply() }
                        SettingSwitch("বাংলাদেশি নাটক অনুমোদন", allowDrama) { allowDrama = it; prefs.edit().putBoolean(K_DRAMA, it).apply() }
                        OutlinedTextField(customRules, { customRules = it; prefs.edit().putString(K_CUSTOM, it).apply() }, label = { Text("নিজস্ব AI ফিল্টার নিয়ম (ঐচ্ছিক)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                        Text("নিরাপত্তা: API key অ্যাপের মধ্যে রাখা হলে তা পুরোপুরি গোপন থাকে না। প্রকাশের আগে backend proxy ও API restriction ব্যবহার করুন।", color = Color(0xFFFFB74D), fontSize = 11.sp)
                    }
                }
            } },
            confirmButton = { TextButton(onClick = { ytKey = ytd.trim(); gemKey = gemd.trim(); prefs.edit().putString(K_YT, ytKey).putString(K_GEM, gemKey).apply(); settingsOpen = false; videos = emptyList(); next = null; scope.launch { load(activeQuery) } }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { settingsOpen = false }) { Text("Close") } })
    }
}

@Composable private fun SettingSwitch(label: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Text(label, Modifier.weight(1f), color = Color.White); Switch(value, change) }
}

private object Passwords {
    fun hash(password: String, salt: ByteArray): String {
        if (salt.isEmpty()) return ""
        val spec = PBEKeySpec(password.toCharArray(), salt, 120000, 256)
        return try { Base64.encodeToString(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, Base64.NO_WRAP) } finally { spec.clearPassword() }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PlayerScreen(video: VideoItem, onBack: () -> Unit) {
    val context = LocalContext.current
    var failure by remember(video.id) { mutableStateOf("") }
    var webView by remember { mutableStateOf<WebView?>(null) }
    DisposableEffect(video.id) { onDispose { webView?.apply { stopLoading(); loadUrl("about:blank"); removeAllViews(); destroy() }; webView = null } }
    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Row(Modifier.fillMaxWidth().background(Color(0xFF111111)), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, null, tint = Color.White) }
            Text("Omini Player", color = Color.White, fontWeight = FontWeight.Bold)
        }
        AndroidView(factory = { c ->
            WebView(c).apply {
                webView = this; setBackgroundColor(android.graphics.Color.BLACK)
                settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = true; settings.loadsImagesAutomatically = true
                settings.useWideViewPort = true; settings.loadWithOverviewMode = true
                webChromeClient = object : WebChromeClient() {
                    private var custom: View? = null; private var callback: CustomViewCallback? = null
                    override fun onShowCustomView(view: View?, cb: CustomViewCallback?) {
                        val host = (c as? android.app.Activity)?.window?.decorView as? FrameLayout
                        if (view == null || host == null || custom != null) { cb?.onCustomViewHidden(); return }
                        custom = view; callback = cb; host.addView(view, FrameLayout.LayoutParams(-1, -1))
                        view.systemUiVisibility = 5894 or View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    }
                    override fun onHideCustomView() {
                        val host = (c as? android.app.Activity)?.window?.decorView as? FrameLayout
                        custom?.let { host?.removeView(it) }; custom = null; callback?.onCustomViewHidden(); callback = null
                        (c as? android.app.Activity)?.window?.decorView?.systemUiVisibility = View.SYSTEM_UI_FLAG_VISIBLE
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(v: WebView, r: WebResourceRequest, e: WebResourceError) { if (r.isForMainFrame) failure = "প্লেয়ার লোড হয়নি। ইন্টারনেট পরীক্ষা করুন।" }
                }
                val html = """<!DOCTYPE html>
<html>
<head>
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1">
<style>
* { box-sizing:border-box; }
html,body { margin:0; padding:0; width:100%; height:100%; background:#000; color:white; font-family:Arial,sans-serif; overflow:hidden; }
#player { position:absolute; inset:0; width:100%; height:100%; }
iframe { width:100%; height:100%; border:0; }
#message { position:absolute; top:10px; left:8px; right:8px; z-index:5; background:#171717; padding:9px; border-radius:8px; font-size:13px; }
#controls { position:absolute; bottom:12px; left:8px; right:8px; z-index:6; display:flex; flex-wrap:wrap; gap:6px; justify-content:center; }
button { background:#292929; color:white; border:1px solid #777; border-radius:7px; padding:10px; font-size:12px; }
.hidden { display:none !important; }
</style>
</head>
<body>
<div id="message">YouTube Player লোড হচ্ছে...</div>
<div id="player"></div>
<div id="controls">
<button onclick="startAPI()">পদ্ধতি ১: API</button>
<button onclick="tryEmbed(0)">পদ্ধতি ২: YouTube</button>
<button onclick="tryEmbed(1)">পদ্ধতি ৩: No-Cookie</button>
<button onclick="tryEmbed(2)">পদ্ধতি ৪: Fullscreen</button>
<button onclick="nextMethod()">পরবর্তী চেষ্টা</button>
</div>
<script>
const videoId = '${video.id}';
let current = -1;
let ytPlayer = null;
let timer = null;

function message(text) {
  document.getElementById('message').textContent = text;
}

function clearTimer() {
  if (timer) clearTimeout(timer);
  timer = null;
}

function startAPI() {
  clearTimer();
  current = -1;
  message('পদ্ধতি ১: YouTube IFrame API চালু হচ্ছে...');
  document.getElementById('player').innerHTML = '<div id="ytplayer" style="width:100%;height:100%"></div>';

  window.onYouTubeIframeAPIReady = function() {
    try {
      ytPlayer = new YT.Player('ytplayer', {
        width:'100%',
        height:'100%',
        videoId:videoId,
        playerVars:{
          autoplay:0,
          controls:1,
          playsinline:1,
          rel:0,
          fs:1
        },
        events:{
          onReady:function() {
            clearTimer();
            message('YouTube Player প্রস্তুত। Play চাপুন।');
          },
          onError:function(e) {
            message('API Error: ' + e.data + '। পরবর্তী পদ্ধতি চেষ্টা হচ্ছে...');
            nextMethod();
          }
        }
      });
    } catch(e) {
      nextMethod();
    }
  };

  timer = setTimeout(function() {
    if (current === -1) {
      message('API সাড়া দেয়নি। বিকল্প Embed চেষ্টা হচ্ছে...');
      nextMethod();
    }
  }, 15000);

  if (!window.YT || !window.YT.Player) {
    let old = document.getElementById('yt-api');
    if (!old) {
      let script = document.createElement('script');
      script.id = 'yt-api';
      script.src = 'https://www.youtube.com/iframe_api';
      script.onerror = function() { nextMethod(); };
      document.head.appendChild(script);
    } else if (window.YT && window.YT.Player) {
      window.onYouTubeIframeAPIReady();
    }
  } else {
    window.onYouTubeIframeAPIReady();
  }
}

const methods = [
  {
    name:'সাধারণ YouTube Embed',
    url:'https://www.youtube.com/embed/' + videoId + '?controls=1&playsinline=1&rel=0'
  },
  {
    name:'Privacy-Enhanced Embed',
    url:'https://www.youtube-nocookie.com/embed/' + videoId + '?controls=1&playsinline=1&rel=0'
  },
  {
    name:'Fullscreen-compatible Embed',
    url:'https://www.youtube.com/embed/' + videoId + '?controls=1&playsinline=0&fs=1&rel=0'
  }
];

function tryEmbed(index) {
  clearTimer();
  if (index < 0 || index >= methods.length) index = 0;
  current = index;
  ytPlayer = null;

  message('পদ্ধতি ' + (index + 2) + ': ' + methods[index].name + ' চেষ্টা হচ্ছে...');

  let frame = document.createElement('iframe');
  frame.src = methods[index].url;
  frame.title = 'YouTube video player';
  frame.allow = 'accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share';
  frame.referrerPolicy = 'strict-origin-when-cross-origin';
  frame.allowFullscreen = true;

  let container = document.getElementById('player');
  container.innerHTML = '';
  container.appendChild(frame);

  message(methods[index].name + ' লোড হচ্ছে। Play চাপুন।');
}

function nextMethod() {
  clearTimer();
  if (current < 0) {
    tryEmbed(0);
  } else if (current < methods.length - 1) {
    tryEmbed(current + 1);
  } else {
    message('সব In-App Embed পদ্ধতি চেষ্টা করা হয়েছে। ভিডিওটি YouTube-এ খুলে দেখুন।');
  }
}

startAPI();
</script>
</body>
</html>"""
                loadDataWithBaseURL("https://www.youtube.com", html, "text/html", "UTF-8", null)
            }
        }, modifier = Modifier.fillMaxWidth().weight(1f))
        if (failure.isNotBlank()) Text(failure, color = Color.White, modifier = Modifier.padding(12.dp))
        TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=${video.id}"))) }) { Text("YouTube-এ খুলুন") }
        Text(video.title, color = Color.White, modifier = Modifier.padding(12.dp), maxLines = 2)
    }
}

object ContentFilter {
    private val music = listOf("music video","official audio","official song","full song","lyrics","lyric video","remix","karaoke","album","concert","গান","মিউজিক","সংগীত","সঙ্গীত","লিরিক্স")
    private val movies = listOf("full movie","movie trailer","official trailer","feature film","cinema","movie","film","মুভি","সিনেমা","চলচ্চিত্র","ট্রেলার")
    fun allow(v: VideoItem, bm: Boolean, bmov: Boolean, nonEdu: Boolean, drama: Boolean): Boolean {
        val t = (v.title + " " + v.description + " " + v.tags.joinToString(" ")).lowercase()
        if (bm && (v.categoryId == "10" || music.any { t.contains(it) })) return false
        if (bmov && (v.categoryId == "1" || movies.any { t.contains(it) })) return false
        if (drama && t.contains("bangla natok") || drama && t.contains("বাংলা নাটক")) return true
        if (nonEdu && listOf("kpop","bts","blackpink","couple edit","romantic edit","dance challenge","funny reels","প্রেমের রিলস").any { t.contains(it) }) return false
        return true
    }
}

object GeminiFilter {
    fun inspect(key: String, v: VideoItem, bm: Boolean, bmov: Boolean, nonEdu: Boolean, drama: Boolean, custom: String): Pair<VideoItem, Boolean> {
        if (!ContentFilter.allow(v, bm, bmov, nonEdu, drama)) return v to false
        val prompt = """You are Omini's strict video-content classifier. Return ONLY JSON {"allow":true/false,"reason":"short"}.
Rules: reject every song/music video, music performance, movie/film/trailer/movie clip. Reject non-educational low-value short/reel content including idol fan edits, K-pop/BTS/BLACKPINK entertainment edits, couple/romance edits, drama clips that are not educational. Allow educational videos from every country, including AI, science, technology, drones, engineering, tutorials, news explainers, nature, agriculture and documentaries. Bangladeshi scripted natok/story entertainment is allowed by user preference, unless it is a song or movie. Do not reject educational content based only on country. Be conservative: if uncertain, reject. Custom user rules: $custom
Video title: ${v.title}
Channel: ${v.channel}
Description: ${v.description.take(1800)}
Tags: ${v.tags.joinToString(", ")}
CategoryId: ${v.categoryId}
"""
        val imagePart = try {
            val conn = URL(v.thumbnail).openConnection() as HttpURLConnection
            conn.connectTimeout = 8000; conn.readTimeout = 8000
            val bytes = conn.inputStream.use { it.readBytes() }; conn.disconnect()
            JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", Base64.encodeToString(bytes, Base64.NO_WRAP)))
        } catch (_: Exception) { null }
        val parts = JSONArray().put(JSONObject().put("text", prompt))
        if (imagePart != null) parts.put(imagePart)
        val body = JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))
            .put("generationConfig", JSONObject().put("temperature", 0).put("responseMimeType", "application/json"))
        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=${URLEncoder.encode(key, "UTF-8")}")
        val conn = url.openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 20000; conn.readTimeout = 30000
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        val code = conn.responseCode
        val response = (if (code in 200..299) conn.inputStream else conn.errorStream).bufferedReader().use { it.readText() }
        conn.disconnect()
        if (code !in 200..299) throw IllegalStateException("Gemini API error $code: ${response.take(250)}")
        val text = JSONObject(response).getJSONArray("candidates").getJSONObject(0).getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text")
        return try { v to JSONObject(text.trim().removePrefix("```json").removeSuffix("```").trim()).optBoolean("allow", false) } catch (_: Exception) { v to false }
    }
}

object YouTubeApi {
    fun search(key: String, query: String, token: String?): SearchPage {
        val q = URLEncoder.encode(query, "UTF-8")
        val page = token?.let { "&pageToken=${URLEncoder.encode(it, "UTF-8")}" } ?: ""
        val search = get("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&maxResults=50&safeSearch=moderate&q=$q$page&key=${URLEncoder.encode(key, "UTF-8")}")
        val arr = search.optJSONArray("items") ?: return SearchPage(emptyList(), null)
        val list = mutableListOf<VideoItem>()
        for (i in 0 until arr.length()) {
            val it = arr.getJSONObject(i); val id = it.getJSONObject("id").optString("videoId"); if (id.isBlank()) continue
            val s = it.getJSONObject("snippet"); val thumbs = s.optJSONObject("thumbnails")
            val thumb = thumbs?.optJSONObject("high")?.optString("url") ?: thumbs?.optJSONObject("medium")?.optString("url") ?: ""
            list.add(VideoItem(id, s.optString("title"), s.optString("channelTitle"), thumb, s.optString("description"), publishedAt = s.optString("publishedAt")))
        }
        if (list.isEmpty()) return SearchPage(emptyList(), search.optString("nextPageToken").takeIf { it.isNotBlank() })
        val ids = URLEncoder.encode(list.joinToString(",") { it.id }, "UTF-8")
        val details = get("https://www.googleapis.com/youtube/v3/videos?part=snippet&id=$ids&key=${URLEncoder.encode(key, "UTF-8")}").optJSONArray("items")
        val map = mutableMapOf<String, VideoItem>()
        if (details != null) for (i in 0 until details.length()) {
            val o = details.getJSONObject(i); val s = o.getJSONObject("snippet"); val tags = mutableListOf<String>()
            s.optJSONArray("tags")?.let { a -> for (j in 0 until a.length()) tags.add(a.optString(j)) }
            map[o.optString("id")] = VideoItem(o.optString("id"), s.optString("title"), s.optString("channelTitle"), "", s.optString("description"), tags, s.optString("categoryId"))
        }
        return SearchPage(list.map { b -> map[b.id]?.let { b.copy(description = it.description, tags = it.tags, categoryId = it.categoryId) } ?: b }, search.optString("nextPageToken").takeIf { it.isNotBlank() })
    }
    private fun get(url: String): JSONObject {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 20000
        try {
            val code = c.responseCode; val stream = if (code in 200..299) c.inputStream else c.errorStream
            val body = stream.bufferedReader().use { it.readText() }
            if (code !in 200..299) throw IllegalStateException(try { JSONObject(body).getJSONObject("error").getString("message") } catch (_: Exception) { "HTTP $code" })
            return JSONObject(body)
        } finally { c.disconnect() }
    }
}
