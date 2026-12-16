#!/data/data/com.termux/files/usr/bin/bash
set -Eeuo pipefail

echo "=== Omini Android Source Fix ==="

pkg install -y python git

FILE="app/src/main/java/com/omini/app/MainActivity.kt"
GRADLE="app/build.gradle.kts"

if [ ! -f "$FILE" ]; then
    echo "ERROR: MainActivity.kt পাওয়া যায়নি।"
    exit 1
fi

if [ ! -f "$GRADLE" ]; then
    echo "ERROR: app/build.gradle.kts পাওয়া যায়নি।"
    exit 1
fi

python - <<'PY'
from pathlib import Path
import re

p = Path("app/src/main/java/com/omini/app/MainActivity.kt")
s = p.read_text()

old_import = "import androidx.activity.ComponentActivity"
new_import = "import androidx.fragment.app.FragmentActivity"

if old_import in s:
    s = s.replace(old_import, new_import, 1)
elif new_import not in s:
    raise SystemExit("ERROR: Activity import পাওয়া যায়নি।")

old_class = "class MainActivity : ComponentActivity()"
new_class = "class MainActivity : FragmentActivity()"

if old_class in s:
    s = s.replace(old_class, new_class, 1)
elif new_class not in s:
    raise SystemExit("ERROR: MainActivity declaration পাওয়া যায়নি।")

old_callback = "IconButton(onClick = requestSettings)"
new_callback = "IconButton(onClick = { requestSettings() })"

if old_callback in s:
    s = s.replace(old_callback, new_callback, 1)
elif new_callback not in s:
    raise SystemExit("ERROR: Settings callback পাওয়া যায়নি।")

p.write_text(s)

g = Path("app/build.gradle.kts")
gs = g.read_text()

dependency = 'implementation("androidx.fragment:fragment-ktx:1.8.5")'

if dependency not in gs:
    match = re.search(r'\bdependencies\s*\{', gs)
    if not match:
        raise SystemExit("ERROR: dependencies block পাওয়া যায়নি।")
    pos = match.end()
    gs = gs[:pos] + "\n    " + dependency + gs[pos:]
    g.write_text(gs)

print("Source corrections completed.")
print("Fragment dependency added or already present.")
PY

echo "=== Checking changes ==="
git diff --check

git add "$FILE" "$GRADLE"

if ! git diff --cached --quiet; then
    git commit -m "Fix biometric activity and settings callback"
else
    echo "No new changes to commit."
fi

echo "=== Pushing to GitHub ==="
git push -u origin HEAD

echo "=== DONE ==="
echo "এখন GitHub Actions-এ নতুন Build চালু হয়েছে কি না দেখো।"
