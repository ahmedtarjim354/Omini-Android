#!/data/data/com.termux/files/usr/bin/bash
# GitHub-এর v2 ব্রাঞ্চে কোড তোলে, APK বানায় ও ডাউনলোড করে। main ব্রাঞ্চ বদলায় না।
set -euo pipefail
REPO=ahmedtarjim354/Omini-Android
SRC="$(cd "$(dirname "$0")" && pwd)"
WORK="$HOME/omini-upload"

pkg install -y git gh openssh openssl-tool
gh auth status >/dev/null 2>&1 || gh auth login

KEYDIR="$HOME/.omini-keystore"
if [ ! -f "$KEYDIR/omini.p12" ]; then
  mkdir -p "$KEYDIR"; chmod 700 "$KEYDIR"
  openssl req -x509 -newkey rsa:2048 -nodes -days 10000 -subj "/CN=Omini" -keyout "$KEYDIR/key.pem" -out "$KEYDIR/cert.pem" 2>/dev/null
  openssl pkcs12 -export -inkey "$KEYDIR/key.pem" -in "$KEYDIR/cert.pem" -name omini -passout pass:android -out "$KEYDIR/omini.p12"
  rm "$KEYDIR/key.pem" "$KEYDIR/cert.pem"
fi
base64 "$KEYDIR/omini.p12" | tr -d '\n' | gh secret set OMINI_KEYSTORE -R "$REPO"

rm -rf "$WORK"
git clone "git@github.com:$REPO.git" "$WORK"
cd "$WORK"
git checkout v2 2>/dev/null || git checkout -b v2
git rm -rqf --ignore-unmatch .
cp -a "$SRC/." .
git config user.name >/dev/null || git config user.name "$(gh api user -q .login)"
git config user.email >/dev/null || git config user.email "$(gh api user -q '"\(.id)+\(.login)@users.noreply.github.com"')"
git add -A
git diff --cached --quiet || git commit -qm "Omini v3: multiple AI keys with failover, stable signing"
git push -u origin v2

SHA=$(git rev-parse HEAD)
echo "APK বানানো শুরুর অপেক্ষা..."
RUN=""
for i in $(seq 1 30); do
  RUN=$(gh run list -R "$REPO" --commit "$SHA" --json databaseId -q '.[0].databaseId')
  [ -n "$RUN" ] && break
  sleep 5
done
[ -n "$RUN" ] || { echo "Workflow শুরু হয়নি। GitHub-এর Actions ট্যাব দেখুন।"; exit 1; }
gh run watch "$RUN" -R "$REPO" --exit-status || { gh run view "$RUN" -R "$REPO" --log-failed | tail -40; exit 1; }

[ -d "$HOME/storage/downloads" ] || { termux-setup-storage; sleep 8; }
OUT="$HOME/storage/downloads/Omini-v3-$(date +%H%M%S)"
gh run download "$RUN" -R "$REPO" -n Omini-Debug-APK -D "$OUT"
echo "APK রাখা হয়েছে: Downloads/$(basename "$OUT")/app-debug.apk"
