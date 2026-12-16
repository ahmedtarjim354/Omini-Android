#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

FILE="app/src/main/java/com/omini/app/MainActivity.kt"

python - <<'PY'
from pathlib import Path
import re

p = Path("app/src/main/java/com/omini/app/MainActivity.kt")
s = p.read_text()

new_html = r'''val html = """<!DOCTYPE html>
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
</html>"""'''

s, count = re.subn(
    r'val html = """.*?"""',
    lambda _: new_html,
    s,
    count=1,
    flags=re.S
)

if count != 1:
    raise SystemExit("ERROR: Player HTML পাওয়া যায়নি। ফাইল পরিবর্তন করা হয়নি।")

p.write_text(s)
print("Multi-method video player installed.")
PY

git diff --check
git add "$FILE"

if ! git diff --cached --quiet; then
    git commit -m "Add multiple YouTube playback fallback methods"
fi

git push -u origin HEAD

echo "=================================="
echo "MULTI VIDEO PLAYER PUSH COMPLETE"
echo "=================================="
