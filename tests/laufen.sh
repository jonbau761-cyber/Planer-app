#!/bin/bash
# Prüft die Seite und die App-Fassung im Browser. Braucht node mit Playwright. Vorher planer-app/bauen.sh ausführen.
cd "$(dirname "$0")/.."; rm -rf bau; mkdir -p bau/apk; unzip -q download/mein-planer.apk -d bau/apk
# zwei Runden, damit die Gruppen mit der Schwerkraft genug Rechenzeit haben
for r in "a b m t s sp verlauf stein" "schirm schirmjahr app"; do for f in $r; do node tests/seite/$f.js > bau/$f.log 2>&1 & done; wait; done
tail -qn1 bau/schirm.log bau/schirmjahr.log
grep -hE "FEHL|FALSCH|ABBRUCH|Error|parse|Skriptfehler" bau/*.log
