package app.meinplaner.planer;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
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

    static Zaehler lies(Context c, long von) {
        Set<String> ohne = new HashSet<>(); // Startbildschirm und Systemleisten sind keine Apps
        ohne.add("android"); ohne.add("com.android.systemui");
        for (ResolveInfo r : c.getPackageManager().queryIntentActivities(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)) if (!r.activityInfo.packageName.equals("com.android.settings")) ohne.add(r.activityInfo.packageName);
        long jetzt = jetzt();
        Zaehler z = new Zaehler(ohne);
        UsageEvents l = ((UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE)).queryEvents(von, jetzt);
        UsageEvents.Event e = new UsageEvents.Event();
        while (l != null && l.hasNextEvent()) { l.getNextEvent(e); z.ereignis(e.getEventType(), Math.min(e.getTimeStamp(), jetzt), e.getPackageName(), e.getClassName()); }
        z.schluss(((PowerManager) c.getSystemService(Context.POWER_SERVICE)).isInteractive() ? jetzt : z.zuletzt);
        return z;
    }

    static int minuten(long ms) { return (int) Math.round(ms / 60000.0); }

    /** Etwas früher anfangen, damit eine App mitzählt, die über Mitternacht offen war. */
    static int heute(Context c) { long a = beginn(0); return minuten(lies(c, a - 4 * STUNDE).gesamt(a, jetzt())); }

    /** {"ok":true,"tage":{"2026-12-23":128},"apps":[["YouTube",52]]} */
    static JSONObject bericht(Context c, int tage) throws JSONException {
        JSONObject o = new JSONObject().put("ok", erlaubt(c));
        if (!o.getBoolean("ok")) return o;
        Zaehler z = lies(c, beginn(tage - 1) - 4 * STUNDE);
        JSONObject t = new JSONObject();
        // Android hebt die Ereignisse nur einige Tage auf. Ein angeschnittener Tag wird weggelassen.
        for (int i = tage - 1; i >= 0; i--) { long a = beginn(i); if (i == 0 || z.erstes < a) t.put(tag(a), minuten(z.gesamt(a, i == 0 ? jetzt() : beginn(i - 1)))); }
        final List<Object[]> l = new ArrayList<>();
        for (Map.Entry<String, List<long[]>> e : z.zeiten.entrySet()) { int m = minuten(Zaehler.dauer(e.getValue(), beginn(0), jetzt())); if (m > 0) l.add(new Object[]{name(c, e.getKey()), m}); }
        Collections.sort(l, new Comparator<Object[]>() { @Override public int compare(Object[] a, Object[] b) { return (Integer) b[1] - (Integer) a[1]; } });
        JSONArray apps = new JSONArray();
        for (Object[] a : l.subList(0, Math.min(8, l.size()))) apps.put(new JSONArray().put(a[0]).put(a[1]));
        return o.put("tage", t).put("apps", apps);
    }

    static String name(Context c, String paket) {
        PackageManager p = c.getPackageManager();
        try { return p.getApplicationLabel(p.getApplicationInfo(paket, 0)).toString(); } catch (PackageManager.NameNotFoundException e) { return paket.substring(paket.lastIndexOf('.') + 1); }
    }
}
