#!/bin/bash
# Baut ../update/planer.upd (holt sich die App selbst) und ../download/mein-planer.apk (zum Installieren).
# Braucht: aapt apksigner zipalign dalvik-exchange libandroid-23-java, ein JDK ab 11, python3.
# Der Schlüssel liegt absichtlich nicht im Repository:  SCHLUESSEL=/pfad/schluessel.jks ./bauen.sh
set -euo pipefail
cd "$(dirname "$0")"; J=/usr/lib/android-sdk/platforms/android-23/android.jar; K=${SCHLUESSEL:-schluessel.jks}; PW=${SCHLUESSEL_PASSWORT:-mein-planer}
# Kleinste versionCode, mit der die neue Seite läuft. Erhöhen, wenn die Seite etwas Neues aus Planer.java braucht.
MINDESTENS=3
[ -f "$K" ] || { echo "Schlüssel fehlt: $K. Keinen neuen anlegen, sonst nimmt die installierte App keine Updates mehr an."; exit 1; }
B=$(mktemp -d); trap 'rm -rf "$B"' EXIT; mkdir -p "$B/assets" "$B/k" ../update ../download; STAND=$(date +%s)
python3 seite.py ../planer/index.html "$B/assets/index.html" "$STAND"; cp fonts/* "$B/assets/"; echo "$STAND" > "$B/assets/stand.txt"
keytool -exportcert -keystore "$K" -storepass "$PW" -alias planer -file "$B/assets/zert.der" 2>/dev/null
node -e 'const h=require("fs").readFileSync(process.argv[1],"utf8");for(const m of h.matchAll(/<script>([\s\S]*?)<\/script>/g))new Function(m[1])' "$B/assets/index.html"
aapt package -f -M AndroidManifest.xml -S res -A "$B/assets" -I "$J" -F "$B/a.apk" -0 arsc -0 woff2
javac -nowarn -Xlint:-options -source 8 -target 8 -encoding UTF-8 -bootclasspath "$J" -d "$B/k" src/app/meinplaner/planer/*.java
dalvik-exchange --dex --min-sdk-version=26 --output="$B/classes.dex" "$B/k"
(cd "$B" && aapt add a.apk classes.dex >/dev/null)
zipalign -f -p 4 "$B/a.apk" "$B/b.apk"
apksigner sign --ks "$K" --ks-pass "pass:$PW" --ks-key-alias planer --out "$B/c.apk" "$B/b.apk"; apksigner verify --min-sdk-version 26 "$B/c.apk"
java Unterschrift.java "$K" "$PW" "$B/assets/index.html" "$STAND" "$MINDESTENS" "$B/planer.upd"
mv "$B/c.apk" ../download/mein-planer.apk; mv "$B/planer.upd" ../update/planer.upd; echo "fertig, Stand $STAND"
