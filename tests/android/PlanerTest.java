package app.meinplaner.planer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.webkit.*;
import java.io.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = {26, 34, 35})
public class PlanerTest {
  Planer p; Planer.Bruecke b;
  @Before public void auf() { p = Robolectric.setupActivity(Planer.class); b = (Planer.Bruecke) shadowOf(p.web).getJavascriptInterface("PlanerApp"); }
  static final String BASIS = "https://" + Planer.HOST + "/";

  @Test public void startetMitEigenerSeite() { assertEquals(BASIS + "index.html", shadowOf(p.web).getLastLoadedUrl()); assertNotNull(b); assertTrue(p.web.getSettings().getJavaScriptEnabled()); assertFalse(p.web.getSettings().getAllowFileAccess()); }
  @Test public void liefertNurEigeneDateien() throws Exception {
    WebResourceResponse r = p.datei(Uri.parse(BASIS + "index.html")); assertEquals("text/html", r.getMimeType()); assertTrue(new String(Planer.lies(r.getData()), "UTF-8").contains("Mein Planer"));
    assertEquals("font/woff2", p.datei(Uri.parse(BASIS + "figtree.woff2")).getMimeType());
    for (String u : new String[]{BASIS + "fehlt.js", BASIS + "../AndroidManifest.xml", "https://example.com/index.html"}) assertEquals(u, 404, p.datei(Uri.parse(u)).getStatusCode());
  }
  @Test public void speichertUeberNeustart() {
    assertEquals("", b.lesen(false)); assertTrue(b.schreiben("[\"Zahnärztin – 16 Uhr €\"]")); assertTrue(b.schreiben("[\"zwei\"]"));
    Planer q = Robolectric.buildActivity(Planer.class).setup().get(); Planer.Bruecke c = (Planer.Bruecke) shadowOf(q.web).getJavascriptInterface("PlanerApp");
    assertEquals("[\"zwei\"]", c.lesen(false)); assertTrue(c.schreiben("[\"drei äöü\"]")); assertTrue(c.schreiben("[\"vier\"]"));
    assertEquals("[\"vier\"]", c.lesen(false)); assertEquals("Stand vor dem Start", "[\"zwei\"]", c.lesen(true));
  }
  @Test public void sicherungSpeichern() throws Exception {
    b.sichern("planer.json", "{\"a\":\"ü\"}"); shadowOf(android.os.Looper.getMainLooper()).idle();
    Intent i = shadowOf(p).getNextStartedActivity(); assertEquals(Intent.ACTION_CREATE_DOCUMENT, i.getAction()); assertEquals("planer.json", i.getStringExtra(Intent.EXTRA_TITLE));
    ByteArrayOutputStream o = new ByteArrayOutputStream(); Uri u = Uri.parse("content://ablage/1"); shadowOf(p.getContentResolver()).registerOutputStream(u, o);
    shadowOf(p).receiveResult(i, Activity.RESULT_OK, new Intent().setData(u)); assertEquals("{\"a\":\"ü\"}", o.toString("UTF-8")); assertEquals("Sicherung gespeichert", org.robolectric.shadows.ShadowToast.getTextOfLatestToast());
  }
  @Test public void sicherungLaden() {
    final Uri[][] e = new Uri[1][]; final int[] n = {0}; ValueCallback<Uri[]> cb = v -> { e[0] = v; n[0]++; };
    Uri u = Uri.parse("content://ablage/2");
    assertTrue(shadowOf(p.web).getWebChromeClient().onShowFileChooser(p.web, cb, null)); shadowOf(p).receiveResult(shadowOf(p).getNextStartedActivity(), Activity.RESULT_OK, new Intent().setData(u)); assertArrayEquals(new Uri[]{u}, e[0]);
    shadowOf(p.web).getWebChromeClient().onShowFileChooser(p.web, cb, null); shadowOf(p).receiveResult(shadowOf(p).getNextStartedActivity(), Activity.RESULT_CANCELED, null); assertNull(e[0]); assertEquals(2, n[0]);
  }
  @Test public void zurueckTaste() {
    p.onBackPressed(); shadowOf(p.web).getLastEvaluatedJavascriptCallback().onReceiveValue("true"); assertFalse(p.isFinishing());
    p.onBackPressed(); shadowOf(p.web).getLastEvaluatedJavascriptCallback().onReceiveValue("false"); assertTrue(p.isFinishing());
  }
  @Test public void leistenUndKopieren() {
    b.leisten("#2b0d22", "#4d1d3e", true); b.kopieren("Text"); shadowOf(android.os.Looper.getMainLooper()).idle();
    assertEquals(0xff2b0d22, p.getWindow().getStatusBarColor()); assertEquals("Text", ((android.content.ClipboardManager) p.getSystemService(Activity.CLIPBOARD_SERVICE)).getPrimaryClip().getItemAt(0).getText().toString());
  }
  @Test public void startfarbeUndSymbol() {
    assertEquals("keine", p.getPreferences(0).getString("grund", "keine")); b.leisten("#1f2429", "#23282d", true); shadowOf(android.os.Looper.getMainLooper()).idle();
    Planer neu = Robolectric.setupActivity(Planer.class); assertEquals("#1f2429", neu.getPreferences(0).getString("grund", "keine"));
    android.graphics.drawable.AdaptiveIconDrawable d = (android.graphics.drawable.AdaptiveIconDrawable) neu.getDrawable(neu.getResources().getIdentifier("icon", "mipmap", neu.getPackageName())); assertNotNull(d.getBackground()); assertNotNull(d.getForeground());
    if (android.os.Build.VERSION.SDK_INT >= 33) assertNotNull(d.getMonochrome());
  }
  @SuppressWarnings("deprecation") @Test public void linksGehenInDenBrowser() {
    WebViewClient c = shadowOf(p.web).getWebViewClient(); assertTrue(c.shouldOverrideUrlLoading(p.web, "https://claude.ai/new")); assertEquals(Intent.ACTION_VIEW, shadowOf(p).getNextStartedActivity().getAction());
    assertTrue(c.shouldOverrideUrlLoading(p.web, "intent://x")); assertNull(shadowOf(p).getNextStartedActivity()); assertFalse(c.shouldOverrideUrlLoading(p.web, BASIS + "index.html"));
  }
  @Test public void pauseUndEnde() { ((org.robolectric.android.controller.ActivityController<Planer>) Robolectric.buildActivity(Planer.class).setup()).pause().stop().restart().start().resume().pause().stop().destroy(); }
  @Test public void nurNoetigeRechte() throws Exception { String a = "android.permission."; assertArrayEquals(new String[]{a + "INTERNET", a + "PACKAGE_USAGE_STATS", a + "POST_NOTIFICATIONS", a + "RECEIVE_BOOT_COMPLETED"}, p.getPackageManager().getPackageInfo(p.getPackageName(), android.content.pm.PackageManager.GET_PERMISSIONS).requestedPermissions); }
}
