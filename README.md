# Planer-app

<img src="download/logo.png" width="96" alt="Logo: Marmor mit einem goldenen Riss in Form eines Hakens">

Persönlicher Planer als Android-App: Heute, Woche, Sport (Calisthenics), Ziele, Jahr. Alle Einträge und die Bildschirmzeit bleiben auf dem Handy.

## App installieren

`download/mein-planer.apk` auf dem Handy öffnen. Danach holt sich die App neue Versionen beim Öffnen selbst.

## Was wo liegt

| Ordner | Inhalt |
|---|---|
| `planer/index.html` | der ganze Planer: Aussehen und Funktionen |
| `planer/steine.py` | erzeugt die Bilder der Gesteine und schreibt sie in `index.html` |
| `planer-app/` | die Android-Hülle und das Bau-Skript |
| `update/planer.upd` | die aktuelle Fassung, die sich die App holt |
| `download/` | die App-Datei zum Installieren |
| `tests/` | Prüfungen für Seite und App |

## Etwas ändern

1. `planer/index.html` bearbeiten.
2. `SCHLUESSEL=/pfad/schluessel.jks ./planer-app/bauen.sh`
3. `./tests/laufen.sh`
4. Alles nach `main` hochladen. Die App sieht die neue Fassung beim nächsten Öffnen, spätestens nach etwa fünf Minuten.

Nur wenn sich `planer-app/src`, `res` oder `AndroidManifest.xml` ändern, muss die App-Datei einmal neu installiert werden. Dann `versionCode` erhöhen. Braucht die Seite diese Änderung zwingend, auch `MINDESTENS` in `bauen.sh`.

## Bildschirmzeit, Wasser und Sand

- `Nutzung.java` zählt aus den Nutzungsdaten von Android, wie lange Apps zu sehen waren. Den Zugriff schaltet man einmal in den Einstellungen frei. `Erinnerung.java` meldet sich vor und beim Erreichen des Ziels.
- Android hebt die Daten nur einige Tage auf. Der Planer merkt sich deshalb für jeden Tag die Gesamtzeit (`sc` in Minuten) und die Zeit der größten zwölf Apps (`ap`). Beides bleibt auf dem Handy.
- Für die Zeit davor gibt es ab 1.5 einen Rückblick: Android hebt Monatssummen je App etwa ein halbes Jahr auf. `Nutzung.rueckblick` verteilt sie auf Kalendermonate, der Planer speichert sie je Monat (`rb`) und benutzt sie nur für Tage, die er nicht selbst gezählt hat. Die Werte sind ungefähr und in der Karte unter „Jahr“ an offenen Punkten zu erkennen.
- Wasser und Sand sind gerechnete Teilchen (`wasserglas` und `sanduhr` in `index.html`). Der Sand ist eine dichte, fließende Masse: Druck und Reibung werden auf einem groben Gitter gerechnet, die Körner fließen mit und verhaken sich nicht. Beide laufen in eigenen Prozessen und nur, solange sie zu sehen sind. Die Richtung der Schwerkraft kommt vom Lagesensor.

## Sicherheit

Die App nimmt nur Fassungen an, die mit dem Schlüssel der App unterschrieben und neuer als die laufende sind. Startet eine neue Fassung dreimal nicht, gilt wieder die eingebaute.

**Der Schlüssel (`schluessel.jks`) gehört nie in dieses Repository.** Ohne ihn lassen sich keine Updates mehr ausliefern.

## Aussehen

Gesteine stehen in `planer/steine.py`, eine Funktion je Stein. Nach einer Änderung `python3 planer/steine.py` ausführen (braucht numpy und Pillow). Rissmaterialien und Rissformen stehen in `index.html` bei `RISS` und `FORM_R`. Die Risse selbst werden beim Öffnen gezeichnet.

Das App-Symbol zeichnet `node planer-app/logo.js`.

Schriften: Figtree und Cinzel, SIL Open Font License (siehe `planer-app/fonts`).
