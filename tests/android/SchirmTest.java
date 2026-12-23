package app.meinplaner.planer;
import static org.junit.Assert.*;
import static org.robolectric.Shadows.shadowOf;
import android.app.*;
import android.app.usage.*;
import android.content.*;
import android.content.pm.*;
import android.hardware.*;
import android.os.*;
import android.provider.Settings;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.*;

@RunWith(RobolectricTestRunner.class) @Config(sdk = {26, 34, 35})
public class SchirmTest {
  static final int M = 60000, A = Nutzung.VORN, B = Nutzung.HINTEN, G = Nutzung.GESTOPPT, AUS = Nutzung.BILD_AUS;
  Application c; long null0;
  @Before public void auf() {
    TimeZone.setDefault(TimeZone.getTimeZone("Europe/Berlin")); c = RuntimeEnvironment.getApplication(); zeit(2026, 12, 23, 20, 0); null0 = Nutzung.beginn(0);
    ActivityInfo ai = new ActivityInfo(); ai.packageName = "start.er"; ai.name = "Start"; ResolveInfo r = new ResolveInfo(); r.activityInfo = ai;
    shadowOf(c.getPackageManager()).addResolveInfoForIntent(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), r);
  }
  @After public void zu() { Nutzung.gestellt = 0; }
  static void zeit(int j, int mo, int t, int h, int m) { Calendar k = Calendar.getInstance(); k.clear(); k.set(j, mo - 1, t, h, m); Nutzung.gestellt = k.getTimeInMillis(); }
  void darf(boolean x) { ShadowAppOpsManager o = shadowOf((AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE)); o.setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.getPackageName(), x ? AppOpsManager.MODE_ALLOWED : AppOpsManager.MODE_IGNORED); }
  void e(String p, String k, double min, int art) { shadowOf((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).addEvent(ShadowUsageStatsManager.EventBuilder.buildEvent().setPackage(p).setClass(k).setTimeStamp(null0 + (long) (min * M)).setEventType(art).build()); }
  void app(String p, double von, double bis) { e(p, "Haupt", von, A); e(p, "Haupt", bis, B); e(p, "Haupt", bis + .02, G); }
  static Nutzung.Zaehler z(Object... x) { Nutzung.Zaehler z = new Nutzung.Zaehler(new HashSet<>(Arrays.asList("start"))); for (int i = 0; i < x.length; i += 4) z.ereignis((Integer) x[i], (Integer) x[i + 1], (String) x[i + 2], (String) x[i + 3]); return z; }
  static long g(Nutzung.Zaehler z) { return z.gesamt(0, 100000); }

  @Test public void zaehltFenster() {
    assertEquals("einfach", 50, g(z(A, 10, "a", "x", B, 60, "a", "x")));
    assertEquals("zweites Fenster derselben App, Stopp kommt spät", 90, g(z(A, 10, "a", "x", B, 50, "a", "x", A, 50, "a", "x", G, 55, "a", "x", B, 100, "a", "x", G, 101, "a", "x")));
    assertEquals("angehalten fehlt", 40, g(z(A, 10, "a", "x", G, 50, "a", "x")));
    assertEquals("Bildschirm aus", 20, g(z(A, 10, "a", "x", AUS, 30, "android", null, B, 45, "a", "x")));
    assertEquals("Startbildschirm zählt nicht und beendet", 20, g(z(A, 10, "a", "x", A, 30, "start", "s", B, 90, "start", "s")));
    assertEquals("geteilter Bildschirm zählt einmal", 40, g(z(A, 10, "a", "x", A, 20, "b", "y", B, 40, "a", "x", B, 50, "b", "y")));
    assertEquals("Akku leer", 15, g(z(A, 10, "a", "x", 5, 25, "a", "x", Nutzung.HANDY_AN, 900, "android", null)));
    assertEquals("Ende ohne Anfang", 0, g(z(B, 30, "a", "x"))); assertEquals("doppelter Anfang", 50, g(z(A, 10, "a", "x", A, 20, "a", "x", B, 60, "a", "x")));
    assertEquals("nur der Ausschnitt", 25, z(A, 10, "a", "x", B, 60, "a", "x").gesamt(20, 45));
  }
  @Test public void berichtUeberTage() throws Exception {
    darf(true); for (int d = -6; d < 0; d++) app("de.foto", d * 1440 + 600, d * 1440 + 600 + 100 - d); // -1: 101 Minuten, -2: 102 …
    app("de.nacht", -20, 30); app("de.foto", -1500, -1490); app("de.foto", 480, 520); app("de.post", 600, 610.4); app("start.er", 610.5, 700);
    JSONObject o = Nutzung.bericht(c, 9), t = o.getJSONObject("tage"); assertTrue(o.getBoolean("ok"));
    assertEquals("30 nach Mitternacht + 40 + 10", 80, t.getInt("2026-12-23")); assertEquals("101 + 20 vor Mitternacht", 121, t.getInt("2026-12-22")); assertEquals(105, t.getInt("2026-12-18")); assertFalse("angeschnittener Tag fehlt", t.has("2026-12-17"));
    assertEquals("[[\"foto\",40],[\"nacht\",30],[\"post\",10]]", o.getJSONArray("apps").toString());
    JSONObject je = o.getJSONObject("je"); assertEquals("je Tag dieselben Tage", new TreeSet<>(tasten(t)), new TreeSet<>(tasten(je)));
    assertEquals("[[\"foto\",101],[\"nacht\",20]]", je.getJSONArray("2026-12-22").toString()); assertEquals(o.getJSONArray("apps").toString(), je.getJSONArray("2026-12-23").toString());
    assertEquals("[\"2026-12-22\",\"2026-12-23\"]", new JSONArray(new TreeSet<>(tasten(Nutzung.bericht(c, 2).getJSONObject("tage")))).toString()); assertEquals(80, Nutzung.heute(c));
  }
  @Test public void appsJeTag() throws Exception {
    darf(true); app("de.alt", -3000, -2999); app("de.post", 10, 15); app("com.post", 20, 27); app("de.kurz", 30, 30.3); for (int i = 0; i < 20; i++) app("x.a" + (char) ('a' + i), 40 + i * 30, 42 + i * 30 + i * .5);
    JSONArray a = Nutzung.bericht(c, 2).getJSONObject("je").getJSONArray("2026-12-23"); assertEquals("höchstens zwölf", 12, a.length()); assertEquals("gleicher Name zusammen", "[\"post\",12]", a.getJSONArray(0).toString()); assertFalse("unter einer halben Minute", a.toString().contains("kurz"));
    assertEquals(8, Nutzung.bericht(c, 2).getJSONArray("apps").length());
  }

  void summe(String p, long von, long bis, double min) { shadowOf((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).addUsageStats(UsageStatsManager.INTERVAL_MONTHLY, ShadowUsageStatsManager.UsageStatsBuilder.newBuilder().setPackageName(p).setFirstTimeStamp(von).setLastTimeStamp(bis).setTotalTimeInForeground((long) (min * M)).build()); }
  static long am(int mo, int t) { Calendar k = Calendar.getInstance(); k.clear(); k.set(2026, mo - 1, t); return k.getTimeInMillis(); }
  @Test public void rueckblickAufMonateVerteilt() throws Exception {
    darf(true); // Androids Monate beginnen irgendwann: 14. August bis 13. September, dann bis 13. Oktober
    summe("de.film", am(8, 14), am(9, 13), 3000); summe("de.post", am(8, 14), am(9, 13), 600); summe("start.er", am(8, 14), am(9, 13), 900); summe("de.nie", am(8, 14), am(9, 13), 0);
    summe("de.film", am(9, 13), am(10, 13), 6000);
    JSONObject o = Nutzung.rueckblick(c), m = o.getJSONObject("monate"); assertTrue(o.getBoolean("ok")); assertEquals("[2026-08, 2026-09, 2026-10]", new TreeSet<>(tasten(m)).toString());
    monat(m, "2026-08", 14, 31, 18, 2160, "[[\"film\",1800],[\"post\",360]]"); monat(m, "2026-09", 1, 30, 30, 5040, "[[\"film\",4800],[\"post\",240]]"); monat(m, "2026-10", 1, 12, 12, 2400, "[[\"film\",2400]]");
  }
  static void monat(JSONObject o, String k, int von, int bis, double t, int m, String a) throws Exception { JSONObject x = o.getJSONObject(k); assertEquals(k, von, x.getInt("von")); assertEquals(k, bis, x.getInt("bis")); assertEquals(k, t, x.getDouble("t"), .01); assertEquals(k, m, x.getInt("m")); assertEquals(k, a, x.getJSONArray("a").toString()); }
  @Test public void rueckblickOhneUnsinn() throws Exception {
    darf(false); assertEquals("{\"ok\":false}", Nutzung.rueckblick(c).toString()); darf(true); assertEquals("{\"ok\":true,\"monate\":{}}", Nutzung.rueckblick(c).toString());
    summe("de.film", am(7, 1), am(7, 2) - 60 * M, 50); summe("de.film", am(8, 1), am(8, 3), 3000); assertEquals("zu kurz und unmöglich lang", 0, Nutzung.rueckblick(c).getJSONObject("monate").length());
    summe("de.film", am(12, 1), am(12, 31), 2200); JSONObject x = Nutzung.rueckblick(c).getJSONObject("monate").getJSONObject("2026-12"); assertEquals("endet spätestens jetzt", 23, x.getInt("bis")); assertEquals(22.8, x.getDouble("t"), .01); assertEquals(2200, x.getInt("m"));
  }
  static List<String> tasten(JSONObject o) { List<String> l = new ArrayList<>(); for (Iterator<String> i = o.keys(); i.hasNext(); ) l.add(i.next()); return l; }
  @Test public void laufendeAppZaehltMit() { darf(true); e("de.foto", "Haupt", 1170, A); shadowOf((PowerManager) c.getSystemService(Context.POWER_SERVICE)).turnScreenOn(true); assertEquals("19:30 bis jetzt 20:00", 30, Nutzung.heute(c)); }
  @Test public void ohneZugriff() throws Exception { darf(false); assertFalse(Nutzung.erlaubt(c)); assertEquals("{\"ok\":false}", Nutzung.bericht(c, 9).toString()); }

  ShadowAlarmManager.ScheduledAlarm wecker() { List<ShadowAlarmManager.ScheduledAlarm> l = shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms(); assertTrue("höchstens einer", l.size() < 2); return l.isEmpty() ? null : l.get(0); }
  List<String> post() { List<String> l = new ArrayList<>(); for (Notification n : shadowOf((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).getAllNotifications()) { assertNotNull(n.getSmallIcon()); assertEquals("schirm", n.getChannelId()); l.add(shadowOf(n).getContentTitle() + "|" + shadowOf(n).getContentText()); } ((NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE)).cancelAll(); return l; }
  static long in() { return Nutzung.gestellt; }
  @Test public void erinnertZweimal() {
    darf(true); app("de.foto", 600, 700); Erinnerung.ziel(c, 180, true); assertEquals("100 von 150: frühestens in 50 Minuten", in() + 50L * M, wecker().triggerAtTime); assertEquals("weckt das Handy nicht", AlarmManager.RTC, wecker().type); assertTrue(post().isEmpty());
    Erinnerung.pruefe(c, true); assertTrue(post().isEmpty());
    app("de.foto", 1000, 1052); Erinnerung.pruefe(c, true); assertEquals("[Noch 28 Minuten bis zu deinem Ziel|Heute 2 h 32 min Bildschirmzeit, höchstens 3 h.]", post().toString()); assertEquals(in() + 28L * M, wecker().triggerAtTime);
    Erinnerung.pruefe(c, true); assertTrue("nur einmal", post().isEmpty());
    app("de.foto", 1060, 1091); Erinnerung.pruefe(c, true); assertEquals("[Dein Bildschirmzeit-Ziel ist erreicht|Heute 3 h 3 min Bildschirmzeit, höchstens 3 h.]", post().toString()); assertEquals("morgen wieder", Nutzung.beginn(-1) + 150L * M, wecker().triggerAtTime);
    Erinnerung.pruefe(c, true); assertTrue(post().isEmpty());
    zeit(2026, 12, 24, 3, 0); Erinnerung.pruefe(c, true); assertTrue("neuer Tag", post().isEmpty()); assertEquals(in() + 150L * M, wecker().triggerAtTime);
  }
  @Test public void erinnertNichtWennOffenOderAus() {
    darf(true); app("de.foto", 600, 800); Erinnerung.ziel(c, 180, true); assertTrue("App ist offen", post().isEmpty()); Erinnerung.pruefe(c, true); assertTrue(post().isEmpty());
    Erinnerung.ziel(c, 240, true); assertEquals("200 von 210", in() + 10L * M, wecker().triggerAtTime); Erinnerung.ziel(c, 240, false); assertNull(wecker()); Erinnerung.ziel(c, 240, true); darf(false); Erinnerung.pruefe(c, true); assertNull(wecker()); assertTrue(post().isEmpty());
    assertEquals(150, Erinnerung.vorher(180)); assertEquals(30, Erinnerung.vorher(45)); assertEquals(10, Erinnerung.vorher(15));
  }
  @Test public void nachNeustartWieder() throws Exception {
    darf(true); app("de.foto", 600, 700); Erinnerung.ziel(c, 180, true); ((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).cancel(wecker().operation); assertNull(wecker());
    c.sendBroadcast(new Intent(Intent.ACTION_BOOT_COMPLETED).setPackage(c.getPackageName())); for (int i = 0; i < 100 && shadowOf((AlarmManager) c.getSystemService(Context.ALARM_SERVICE)).getScheduledAlarms().isEmpty(); i++) { shadowOf(Looper.getMainLooper()).idle(); Thread.sleep(20); } assertNotNull(wecker());
  }

  Planer p; Planer.Bruecke b; void offen() { p = Robolectric.setupActivity(Planer.class); b = (Planer.Bruecke) shadowOf(p.web).getJavascriptInterface("PlanerApp"); }
  static void ruhe() { shadowOf(Looper.getMainLooper()).idle(); }
  @Test public void brueckeZaehlt() throws Exception {
    darf(true); app("de.foto", 600, 700); offen(); b.nutzung(9); for (int i = 0; i < 100 && !String.valueOf(shadowOf(p.web).getLastEvaluatedJavascript()).contains("appNutzung"); i++) { ruhe(); Thread.sleep(20); }
    String j = shadowOf(p.web).getLastEvaluatedJavascript(); assertTrue(j, j.startsWith("window.appNutzung&&appNutzung({\"ok\":true") && j.contains("\"2026-12-23\":100") && j.contains("[\"foto\",100]")); assertFalse(p.zaehlt.get());
  }
  @Test public void brueckeBlicktZurueck() throws Exception {
    darf(true); summe("de.film", am(9, 1), am(10, 1), 3000); offen(); b.rueckblick(); for (int i = 0; i < 100 && !String.valueOf(shadowOf(p.web).getLastEvaluatedJavascript()).contains("appRueckblick"); i++) { ruhe(); Thread.sleep(20); }
    String j = shadowOf(p.web).getLastEvaluatedJavascript(); assertTrue(j, j.startsWith("window.appRueckblick&&appRueckblick({\"ok\":true") && j.contains("\"2026-09\"") && j.contains("[\"film\",3000]"));
  }
  @Test public void einstellungenOeffnen() {
    offen(); b.zugriff(); Intent i = shadowOf(p).getNextStartedActivity(); assertEquals(Settings.ACTION_USAGE_ACCESS_SETTINGS, i.getAction()); assertEquals("package:" + p.getPackageName(), i.getDataString());
    b.appinfo(); i = shadowOf(p).getNextStartedActivity(); assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, i.getAction()); assertEquals("package:" + p.getPackageName(), i.getDataString());
  }
  @Test public void fragtNachNachrichten() {
    offen(); if (Build.VERSION.SDK_INT < 33) { assertTrue(b.darfMelden()); b.erlaube(true); ruhe(); assertNull(shadowOf(p).getLastRequestedPermission()); return; }
    assertFalse(b.darfMelden()); b.erlaube(false); ruhe(); assertArrayEquals(new String[]{Planer.MELDEN}, shadowOf(p).getLastRequestedPermission().requestedPermissions);
    while (shadowOf(p).getNextStartedActivity() != null) { } b.erlaube(false); ruhe(); assertNull("nicht noch einmal von selbst", shadowOf(p).getNextStartedActivity());
    b.erlaube(true); ruhe(); assertEquals("android.settings.APP_NOTIFICATION_SETTINGS", shadowOf(p).getNextStartedActivity().getAction()); shadowOf(c).grantPermissions(Planer.MELDEN); assertTrue(b.darfMelden());
  }
  @Test public void lageDesHandys() {
    assertEquals("aufrecht", "-0.0,1.0", Planer.lage(0, 9.81f, 0)); assertEquals("rechte Seite unten", "1.0,0.0", Planer.lage(-9.81f, 0, 0));
    assertEquals("linke Seite oben, Bild gedreht", "-0.0,1.0", Planer.lage(9.81f, 0, 1).replace("0.0,", "-0.0,").replace("--", "-")); assertTrue(Planer.lage(-9.81f, 0, 3).endsWith(",1.0")); assertTrue(Planer.lage(0, -9.81f, 2).endsWith(",1.0"));
    offen(); SensorManager m = (SensorManager) p.getSystemService(Context.SENSOR_SERVICE); shadowOf(m).addSensor(ShadowSensor.newInstance(Sensor.TYPE_ACCELEROMETER)); assertFalse(shadowOf(m).hasListener(p.fuehler)); b.schwerkraft(true); ruhe(); assertTrue(shadowOf(m).hasListener(p.fuehler));
    p.onPause(); assertFalse("App im Hintergrund", shadowOf(m).hasListener(p.fuehler)); p.onResume(); assertTrue(shadowOf(m).hasListener(p.fuehler)); b.schwerkraft(false); ruhe(); assertFalse(shadowOf(m).hasListener(p.fuehler));
  }
}
