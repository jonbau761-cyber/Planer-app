package app.meinplaner.planer;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.PowerManager;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Rechnet aus, wie lange heute und in den letzten Tagen Apps zu sehen waren. Nichts davon verlässt das Handy. */
class Nutzung {
    // Zahlen aus UsageEvents.Event. Einige sind neuer als die SDK, mit der gebaut wird.
    static final int VORN = 1, HINTEN = 2, BILD_AUS = 16, GESTOPPT = 23, HANDY_AUS = 26, HANDY_AN = 27;
    static final int STUNDE = 3600000;
    static long gestellt; // nur für die Prüfungen
    static long jetzt() { return gestellt > 0 ? gestellt : System.currentTimeMillis(); }

    /** Sammelt aus den Ereignissen die Zeiten, in denen ein Fenster offen war. */
    static class Zaehler {
        final Map<String, Long> offen = new HashMap<>();
        final Map<String, List<long[]>> zeiten = new HashMap<>();
        final Set<String> ohne, angehalten = new HashSet<>();
        long erstes = Long.MAX_VALUE, zuletzt;

        Zaehler(Set<String> ohne) { this.ohne = ohne; }

        void ereignis(int art, long t, String paket, String fenster) {
            if (t < erstes) erstes = t;
            String k = paket + "/" + fenster;
            if (art == VORN) { if (ohne.contains(paket)) schluss(t); else if (!offen.containsKey(k)) offen.put(k, t); }
            else if (art == HINTEN) { zu(k, t); angehalten.add(k); }
            // „Gestoppt“ kommt nach „angehalten“, oft erst, wenn dasselbe Fenster ein zweites Mal offen ist. Zählt nur, wenn „angehalten“ fehlt.
            else if (art == GESTOPPT) { if (!angehalten.remove(k)) zu(k, t); }
            else if (art == BILD_AUS || art == HANDY_AUS) schluss(t);
            else if (art == HANDY_AN) schluss(zuletzt); // ohne Abschalten ausgegangen: Akku leer
            zuletzt = Math.max(zuletzt, t);
        }

        void zu(String k, long t) { Long a = offen.remove(k); if (a != null) fertig(k, a, t); }

        void fertig(String k, long von, long bis) {
            String paket = k.substring(0, k.indexOf('/'));
            if (bis <= von) return;
            if (!zeiten.containsKey(paket)) zeiten.put(paket, new ArrayList<long[]>());
            zeiten.get(paket).add(new long[]{von, bis});
        }

        void schluss(long t) { for (Map.Entry<String, Long> e : offen.entrySet()) fertig(e.getKey(), e.getValue(), t); offen.clear(); }

        long gesamt(long von, long bis) {
            List<long[]> l = new ArrayList<>();
            for (List<long[]> z : zeiten.values()) l.addAll(z);
            return dauer(l, von, bis);
        }

        /** Länge aller Zeiten zusammen. Was sich überschneidet, etwa bei geteiltem Bildschirm, zählt einmal. */
        static long dauer(List<long[]> l, long von, long bis) {
            l = new ArrayList<>(l);
            Collections.sort(l, new Comparator<long[]>() { @Override public int compare(long[] a, long[] b) { return Long.compare(a[0], b[0]); } });
            long s = 0, ende = von;
            for (long[] z : l) { long a = Math.max(z[0], ende), b = Math.min(z[1], bis); if (b > a) { s += b - a; ende = b; } }
            return s;
        }
    }

    static boolean erlaubt(Context c) {
        int m = ((AppOpsManager) c.getSystemService(Context.APP_OPS_SERVICE)).checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), c.getPackageName());
        return m == AppOpsManager.MODE_ALLOWED || m == AppOpsManager.MODE_DEFAULT && c.checkCallingOrSelfPermission("android.permission.PACKAGE_USAGE_STATS") == PackageManager.PERMISSION_GRANTED;
    }

    static long beginn(int tageZurueck) {
        Calendar k = Calendar.getInstance();
        k.setTimeInMillis(jetzt());
        k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0);
        k.add(Calendar.DAY_OF_MONTH, -tageZurueck);
        return k.getTimeInMillis();
    }

    static String tag(long t) {
        Calendar k = Calendar.getInstance(); k.setTimeInMillis(t);
        return String.format(Locale.ROOT, "%04d-%02d-%02d", k.get(Calendar.YEAR), k.get(Calendar.MONTH) + 1, k.get(Calendar.DAY_OF_MONTH));
    }

    /** Startbildschirm und Systemleisten sind keine Apps. */
    static Set<String> ohne(Context c) {
        Set<String> ohne = new HashSet<>();
        ohne.add("android"); ohne.add("com.android.systemui");
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) if (!r.activityInfo.packageName.equals("com.android.settings")) ohne.add(r.activityInfo.packageName);
        return ohne;
    }

    static Zaehler lies(Context c, long von) {
        long jetzt = jetzt();
        Zaehler z = new Zaehler(ohne(c));
        UsageEvents l = ((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).queryEvents(von, jetzt);
        UsageEvents.Event e = new UsageEvents.Event();
        while (l != null && l.hasNextEvent()) { l.getNextEvent(e); z.ereignis(e.getEventType(), Math.min(e.getTimeStamp(), jetzt), e.getPackageName(), e.getClassName()); }
        z.schluss(((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive() ? jetzt : z.zuletzt);
        return z;
    }

    static int minuten(long ms) { return (int) Math.round(ms / 60000.0); }

    /** Etwas früher anfangen, damit eine App mitzählt, die über Mitternacht offen war. */
    static int heute(Context c) { long a = beginn(0); return minuten(lies(c, a - 4 * STUNDE).gesamt(a, jetzt())); }

    /** Minuten je App, die längste zuerst: [["YouTube",52]]. Gleicher Name zählt zusammen. */
    static JSONArray liste(Context c, Map<String, Double> ms, int hoechstens) {
        Map<String, Double> m = new HashMap<>();
        for (Map.Entry<String, Double> e : ms.entrySet()) if (e.getValue() >= 30000) { String n = name(c, e.getKey()); m.put(n, e.getValue() + (m.containsKey(n) ? m.get(n) : 0)); }
        List<Map.Entry<String, Double>> l = new ArrayList<>(m.entrySet());
        Collections.sort(l, new Comparator<Map.Entry<String, Double>>() { @Override public int compare(Map.Entry<String, Double> a, Map.Entry<String, Double> b) { int k = Double.compare(b.getValue(), a.getValue()); return k != 0 ? k : a.getKey().compareTo(b.getKey()); } });
        JSONArray j = new JSONArray();
        for (Map.Entry<String, Double> e : l.subList(0, Math.min(hoechstens, l.size()))) j.put(new JSONArray().put(e.getKey()).put(minuten(Math.round(e.getValue()))));
        return j;
    }

    static JSONArray apps(Context c, Zaehler z, long von, long bis, int hoechstens) {
        Map<String, Double> m = new HashMap<>();
        for (Map.Entry<String, List<long[]>> e : z.zeiten.entrySet()) m.put(e.getKey(), (double) Zaehler.dauer(e.getValue(), von, bis));
        return liste(c, m, hoechstens);
    }

    /** {"ok":true,"tage":{"2026-12-23":128},"je":{"2026-12-23":[["YouTube",52]]},"apps":[["YouTube",52]]} */
    static JSONObject bericht(Context c, int tage) throws JSONException {
        JSONObject o = new JSONObject().put("ok", erlaubt(c));
        if (!o.getBoolean("ok")) return o;
        Zaehler z = lies(c, beginn(tage - 1) - 4 * STUNDE);
        JSONObject t = new JSONObject(), je = new JSONObject();
        // Android hebt die Ereignisse nur einige Tage auf. Ein angeschnittener Tag wird weggelassen.
        for (int i = tage - 1; i >= 0; i--) {
            long a = beginn(i), b = i == 0 ? jetzt() : beginn(i - 1);
            if (i == 0 || z.erstes < a) { t.put(tag(a), minuten(z.gesamt(a, b))); je.put(tag(a), apps(c, z, a, b, 12)); }
        }
        return o.put("tage", t).put("je", je).put("apps", apps(c, z, beginn(0), jetzt(), 8));
    }

    /**
     * Was vor dem ersten gezählten Tag war: Android hebt Summen je App für etwa ein halbes Jahr auf, jede über rund einen Monat.
     * Sie beginnen mitten im Monat und werden deshalb gleichmäßig auf die Kalendermonate verteilt.
     * {"ok":true,"monate":{"2026-09":{"von":1,"bis":30,"t":30,"m":5900,"a":[["YouTube",1830]]}}}, t in Tagen, m in Minuten
     */
    static JSONObject rueckblick(Context c) throws JSONException {
        JSONObject o = new JSONObject().put("ok", erlaubt(c));
        if (!o.getBoolean("ok")) return o;
        Set<String> ohne = ohne(c);
        Map<Long, Long> ende = new TreeMap<>(); // Beginn und Ende jeder Summe
        Map<Long, Map<String, Double>> summen = new HashMap<>();
        List<UsageStats> l = ((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, beginn(210), jetzt());
        if (l != null) for (UsageStats s : l) {
            long a = s.getFirstTimeStamp(), b = Math.min(s.getLastTimeStamp(), jetzt());
            if (a <= 0) continue;
            ende.put(a, Math.max(b, ende.containsKey(a) ? ende.get(a) : 0));
            if (!summen.containsKey(a)) summen.put(a, new HashMap<String, Double>());
            Map<String, Double> m = summen.get(a);
            if (!ohne.contains(s.getPackageName())) m.put(s.getPackageName(), s.getTotalTimeInForeground() + (m.containsKey(s.getPackageName()) ? m.get(s.getPackageName()) : 0));
        }
        Map<String, Map<String, Double>> monate = new TreeMap<>(); Map<String, long[]> zeit = new HashMap<>(); // erster und letzter Augenblick, Dauer
        for (Map.Entry<Long, Long> e : ende.entrySet()) {
            long a = e.getKey(), b = e.getValue(), alles = 0;
            for (double d : summen.get(a).values()) alles += (long) d;
            if (b - a < 24 * STUNDE || alles > b - a) continue; // zu kurz oder unmöglich
            Calendar k = Calendar.getInstance();
            for (long von = a; von < b; von = k.getTimeInMillis()) {
                k.setTimeInMillis(von); k.set(Calendar.DAY_OF_MONTH, 1); k.set(Calendar.HOUR_OF_DAY, 0); k.set(Calendar.MINUTE, 0); k.set(Calendar.SECOND, 0); k.set(Calendar.MILLISECOND, 0); k.add(Calendar.MONTH, 1);
                long bis = Math.min(b, k.getTimeInMillis()); String m = tag(von).substring(0, 7);
                if (!monate.containsKey(m)) { monate.put(m, new HashMap<String, Double>()); zeit.put(m, new long[]{von, bis, 0}); }
                long[] z = zeit.get(m); z[1] = Math.max(z[1], bis); z[2] += bis - von;
                Map<String, Double> ziel = monate.get(m);
                for (Map.Entry<String, Double> s : summen.get(a).entrySet()) ziel.put(s.getKey(), s.getValue() * (bis - von) / (b - a) + (ziel.containsKey(s.getKey()) ? ziel.get(s.getKey()) : 0));
            }
        }
        JSONObject j = new JSONObject();
        for (Map.Entry<String, Map<String, Double>> e : monate.entrySet()) {
            long[] z = zeit.get(e.getKey()); double alles = 0;
            for (double d : e.getValue().values()) alles += d;
            if (z[2] < 24 * STUNDE || alles < 60000) continue;
            j.put(e.getKey(), new JSONObject().put("von", Integer.parseInt(tag(z[0]).substring(8))).put("bis", Integer.parseInt(tag(z[1] - 1).substring(8)))
                .put("t", Math.round(z[2] / 8640000.0) / 10.0).put("m", minuten(Math.round(alles))).put("a", liste(c, e.getValue(), 12)));
        }
        return o.put("monate", j);
    }

    static String name(Context c, String paket) {
        PackageManager p = c.getPackageManager();
        try { return p.getApplicationLabel(p.getApplicationInfo(paket, 0)).toString(); } catch (PackageManager.NameNotFoundException e) { return paket.substring(paket.lastIndexOf('.') + 1); }
    }
}
