package app.meinplaner.planer;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.util.AtomicFile;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.Charset;

/** Zeigt den Planer an. Die Seite selbst hat keinen Netzzugriff, neue Fassungen holt nur {@link Nachschub}. */
public class Planer extends Activity {
    static final String HOST = "appassets.androidplatform.net";
    static final Charset UTF8 = Charset.forName("UTF-8");
    static final int SPEICHERN = 1, LADEN = 2;
    WebView web;
    ValueCallback<Uri[]> wahl;
    boolean kopiert;
    volatile boolean neu;
    Nachschub nachschub;
    final java.util.concurrent.atomic.AtomicBoolean sucht = new java.util.concurrent.atomic.AtomicBoolean();
    long gesucht = -1;
    final java.util.concurrent.atomic.AtomicBoolean zaehlt = new java.util.concurrent.atomic.AtomicBoolean();
    boolean schwer;
    volatile String lage = "0,1";
    /** Wohin die Schwerkraft auf dem Bildschirm zeigt: x nach rechts, y nach unten, 1 = Erdanziehung. Schütteln steckt mit drin. */
    final SensorEventListener fuehler = new SensorEventListener() {
        @SuppressWarnings("deprecation")
        @Override public void onSensorChanged(SensorEvent e) { lage = lage(e.values[0], e.values[1], getWindowManager().getDefaultDisplay().getRotation()); }
        @Override public void onAccuracyChanged(Sensor s, int g) { }
    };
    static String lage(float x, float y, int gedreht) {
        float a = gedreht == 1 ? -y : gedreht == 2 ? -x : gedreht == 3 ? y : x, b = gedreht == 1 ? x : gedreht == 2 ? -y : gedreht == 3 ? -x : y;
        return -a / 9.81f + "," + b / 9.81f;
    }
    /** Der Sensor läuft nur, solange die Seite Wasser oder Sand zeigt und die App offen ist. */
    void fuehle(boolean an) {
        SensorManager m = (SensorManager) getSystemService(SENSOR_SERVICE);
        m.unregisterListener(fuehler);
        Sensor s = an ? m.getDefaultSensor(Sensor.TYPE_ACCELEROMETER) : null;
        if (s != null) m.registerListener(fuehler, s, SensorManager.SENSOR_DELAY_GAME);
    }

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        nachschub = new Nachschub(getApplicationContext());
        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor(getPreferences(MODE_PRIVATE).getString("grund", "#dcd9d4"))); // Farbe des zuletzt gewählten Steins, damit beim Start nichts blitzt
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setAllowFileAccess(false);
        web.addJavascriptInterface(new Bruecke(), "PlanerApp");
        web.setWebViewClient(new WebViewClient() {
            @Override public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest r) { return datei(r.getUrl()); }
            @SuppressWarnings("deprecation")
            @Override public boolean shouldOverrideUrlLoading(WebView v, String url) {
                Uri u = Uri.parse(url);
                if (HOST.equals(u.getHost())) return false;
                if ("https".equals(u.getScheme())) try { startActivity(new Intent(Intent.ACTION_VIEW, u)); } catch (ActivityNotFoundException e) { melde("Kein Browser gefunden"); }
                return true;
            }
        });
        web.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb, FileChooserParams p) {
                if (wahl != null) wahl.onReceiveValue(null);
                wahl = cb;
                Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
                try { startActivityForResult(i, LADEN); } catch (ActivityNotFoundException e) { wahl = null; cb.onReceiveValue(null); melde("Keine Dateiauswahl gefunden"); }
                return true;
            }
        });
        setContentView(web);
        web.loadUrl("https://" + HOST + "/index.html");
    }


    void melde(String t) { Toast.makeText(this, t, Toast.LENGTH_LONG).show(); }

    WebResourceResponse datei(Uri u) {
        String p = u.getPath() == null ? "" : u.getPath().replaceFirst("^/+", "");
        if (HOST.equals(u.getHost()) && !p.contains("..")) try {
            byte[] neueste = null;
            if (p.equals("index.html")) { neueste = nachschub.seite(); neu = false; }
            if (neueste != null) return new WebResourceResponse("text/html", "utf-8", new ByteArrayInputStream(neueste));
            String typ = p.endsWith(".html") ? "text/html" : p.endsWith(".woff2") ? "font/woff2" : "application/octet-stream";
            return new WebResourceResponse(typ, p.endsWith(".html") ? "utf-8" : null, getAssets().open(p));
        } catch (IOException e) { /* unten: nicht gefunden */ }
        WebResourceResponse r = new WebResourceResponse("text/plain", "utf-8", new ByteArrayInputStream(new byte[0]));
        r.setStatusCodeAndReasonPhrase(404, "Not Found");
        return r;
    }

    /** Sucht im Hintergrund nach einer neuen Fassung und sagt der Seite Bescheid. */
    void suche(final boolean vonHand) {
        if (!sucht.compareAndSet(false, true)) return;
        gesucht = android.os.SystemClock.elapsedRealtime();
        new Thread(new Runnable() { @Override public void run() {
            String x;
            try { x = nachschub.hole(); } catch (RuntimeException f) { x = Nachschub.FEHLER; }
            sucht.set(false);
            final String e = x;
            runOnUiThread(new Runnable() { @Override public void run() { melde(e, vonHand); } });
        } }).start();
    }

    void melde(String e, boolean vonHand) {
        if (isDestroyed()) return;
        if (e.equals(Nachschub.NEU)) { neu = true; ruf("appNeu", "false"); }
        else if (vonHand || e.equals(Nachschub.DATEI)) ruf("appStand", "'" + e + "'");
    }

    void ruf(String f, String wert) { web.evaluateJavascript("window." + f + "&&" + f + "(" + wert + ")", null); }

    static byte[] lies(InputStream in) throws IOException {
        try {
            java.io.ByteArrayOutputStream o = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[16384];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        } finally { in.close(); }
    }

    static void schreib(File f, byte[] d) throws IOException {
        AtomicFile a = new AtomicFile(f);
        FileOutputStream o = a.startWrite();
        try { o.write(d); a.finishWrite(o); } catch (IOException e) { a.failWrite(o); throw e; }
    }

    static final String MELDEN = "android.permission.POST_NOTIFICATIONS";
    Uri ich() { return Uri.fromParts("package", getPackageName(), null); }
    boolean starte(Intent i) { try { startActivity(i); return true; } catch (ActivityNotFoundException | SecurityException e) { return false; } }
    @Override public void onRequestPermissionsResult(int n, String[] was, int[] wie) { ruf("appDa", "true"); }

    File ablage(boolean alt) { return new File(getFilesDir(), alt ? "planer-vorher.json" : "planer.json"); }

    /** Was die Seite von Android braucht. Geladen wird nur die eigene Seite aus der App. */
    class Bruecke {
        @JavascriptInterface public String lesen(boolean alt) {
            try { return new String(new AtomicFile(ablage(alt)).readFully(), UTF8); } catch (IOException e) { return ""; }
        }
        @JavascriptInterface public synchronized boolean schreiben(String json) {
            try {
                if (!kopiert && ablage(false).exists()) schreib(ablage(true), new AtomicFile(ablage(false)).readFully());
                kopiert = true;
                schreib(ablage(false), json.getBytes(UTF8));
                return true;
            } catch (IOException e) { return false; }
        }
        @JavascriptInterface public void bereit() { nachschub.bereit(); }
        @JavascriptInterface public void suchen() { suche(true); }
        @JavascriptInterface public String version() {
            try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; } catch (Exception e) { return ""; }
        }
        @JavascriptInterface public void leisten(final String oben, final String unten, final boolean dunkel) {
            runOnUiThread(new Runnable() { @Override public void run() {
                getWindow().setStatusBarColor(Color.parseColor(oben));
                getPreferences(MODE_PRIVATE).edit().putString("grund", oben).apply();
                getWindow().setNavigationBarColor(Color.parseColor(unten));
                getWindow().getDecorView().setSystemUiVisibility(dunkel ? 0 : 0x2000 | 0x10); // dunkle Symbole auf hellen Leisten
            } });
        }
        /** Zählt im Hintergrund und ruft dann appNutzung auf. */
        @JavascriptInterface public void nutzung(final int tage) {
            if (!zaehlt.compareAndSet(false, true)) return;
            new Thread(new Runnable() { @Override public void run() {
                String x = null;
                try { x = Nutzung.bericht(getApplicationContext(), Math.max(1, Math.min(tage, 15))).toString(); } catch (org.json.JSONException | RuntimeException e) { /* beim nächsten Mal wieder */ }
                zaehlt.set(false);
                final String j = x;
                if (j != null) runOnUiThread(new Runnable() { @Override public void run() { if (!isDestroyed()) ruf("appNutzung", j); } });
            } }).start();
        }
        /** Die Monate vor dem ersten gezählten Tag. Ruft appRueckblick auf. */
        @JavascriptInterface public void rueckblick() {
            new Thread(new Runnable() { @Override public void run() {
                try { final String j = Nutzung.rueckblick(getApplicationContext()).toString(); runOnUiThread(new Runnable() { @Override public void run() { if (!isDestroyed()) ruf("appRueckblick", j); } }); } catch (org.json.JSONException | RuntimeException e) { /* morgen wieder */ }
            } }).start();
        }
        @JavascriptInterface public void zugriff() {
            if (!starte(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, ich())) && !starte(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))) appinfo();
        }
        @JavascriptInterface public void appinfo() { starte(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, ich())); }
        @JavascriptInterface public void ziel(final int minuten, final boolean erinnern) {
            new Thread(new Runnable() { @Override public void run() { Erinnerung.ziel(getApplicationContext(), minuten, erinnern); } }).start();
        }
        @JavascriptInterface public boolean darfMelden() { return Build.VERSION.SDK_INT < 33 || checkSelfPermission(MELDEN) == PackageManager.PERMISSION_GRANTED; }
        /** Android zeigt die Frage höchstens zweimal. Danach geht es nur noch über die Einstellungen. */
        @JavascriptInterface public void erlaube(final boolean vonHand) {
            runOnUiThread(new Runnable() { @Override public void run() {
                boolean gefragt = getPreferences(MODE_PRIVATE).getBoolean("gefragt", false);
                if (darfMelden() || gefragt && !vonHand) return;
                if (gefragt && !shouldShowRequestPermissionRationale(MELDEN)) { starte(new Intent("android.settings.APP_NOTIFICATION_SETTINGS").putExtra("android.provider.extra.APP_PACKAGE", getPackageName())); return; }
                getPreferences(MODE_PRIVATE).edit().putBoolean("gefragt", true).apply();
                requestPermissions(new String[]{MELDEN}, 3);
            } });
        }
        @JavascriptInterface public void schwerkraft(final boolean an) { runOnUiThread(new Runnable() { @Override public void run() { schwer = an; fuehle(an); } }); }
        @JavascriptInterface public String lage() { return lage; }
        @JavascriptInterface public void sichern(final String name, final String json) {
            try { schreib(new File(getCacheDir(), "sicherung.json"), json.getBytes(UTF8)); } catch (IOException e) { return; }
            runOnUiThread(new Runnable() { @Override public void run() {
                Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/json").putExtra(Intent.EXTRA_TITLE, name);
                try { startActivityForResult(i, SPEICHERN); } catch (ActivityNotFoundException e) { melde("Keine Dateiablage gefunden"); }
            } });
        }
        @JavascriptInterface public void kopieren(final String text) {
            runOnUiThread(new Runnable() { @Override public void run() {
                ((ClipboardManager) getSystemService(CLIPBOARD_SERVICE)).setPrimaryClip(ClipData.newPlainText("Mein Planer", text));
            } });
        }
    }

    @Override protected void onActivityResult(int art, int ergebnis, Intent d) {
        Uri u = ergebnis == RESULT_OK && d != null ? d.getData() : null;
        if (art == LADEN && wahl != null) { wahl.onReceiveValue(u == null ? null : new Uri[]{u}); wahl = null; }
        if (art == SPEICHERN && u != null) try {
            byte[] b = lies(new FileInputStream(new File(getCacheDir(), "sicherung.json")));
            OutputStream o = getContentResolver().openOutputStream(u);
            try { o.write(b); } finally { o.close(); }
            melde("Sicherung gespeichert");
        } catch (Exception e) { melde("Die Sicherung konnte nicht gespeichert werden"); }
    }

    @Override public void onBackPressed() {
        web.evaluateJavascript("!!(window.appZurueck&&appZurueck())", new ValueCallback<String>() {
            @Override public void onReceiveValue(String v) { if (!"true".equals(v)) finish(); }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        if (neu) { neu = false; ruf("appNeu", "true"); }
        else if (gesucht < 0 || android.os.SystemClock.elapsedRealtime() - gesucht > 5 * 60000) suche(false);
    }
    @Override protected void onPause() { web.evaluateJavascript("window.appSichern&&appSichern()", null); super.onPause(); fuehle(false); web.onPause(); }
    @Override protected void onResume() { super.onResume(); web.onResume(); if (schwer) fuehle(true); ruf("appDa", "true"); }
    @Override protected void onDestroy() { web.destroy(); super.onDestroy(); }
}
