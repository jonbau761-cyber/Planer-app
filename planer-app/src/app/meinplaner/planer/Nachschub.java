package app.meinplaner.planer;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.GeneralSecurityException;
import java.security.PublicKey;
import java.security.Signature;
import java.security.cert.CertificateFactory;

/**
 * Holt neue Fassungen der Seite aus dem Repository. Angenommen wird nur, was mit dem Schlüssel der App unterschrieben
 * und neuer als die laufende Fassung ist. Startet eine geladene Fassung dreimal nicht, gilt wieder die aus der App.
 *
 * Aufbau der Datei: Zeile 1 Unterschrift (Base64, SHA256withRSA über alles danach), Zeile 2 "PLANER1 stand mindestversion", dann die Seite.
 */
final class Nachschub {
    static final String AKTUELL = "aktuell", NEU = "neu", OFFLINE = "offline", FEHLER = "fehler", DATEI = "datei";
    static final int MAX = 4 << 20, VERSUCHE = 3;
    String quelle = "https://raw.githubusercontent.com/jonbau761-cyber/Planer-app/main/update/planer.upd";
    PublicKey schluessel;
    int version;
    private final Context c;
    private final SharedPreferences p;
    private long eigen;

    static final class Fassung { long stand; int mindestens; byte[] seite; }

    Nachschub(Context c) {
        this.c = c;
        p = c.getSharedPreferences("nachschub", Context.MODE_PRIVATE);
        try {
            eigen = Long.parseLong(new String(Planer.lies(c.getAssets().open("stand.txt")), Planer.UTF8).trim());
            schluessel = CertificateFactory.getInstance("X.509").generateCertificate(new ByteArrayInputStream(Planer.lies(c.getAssets().open("zert.der")))).getPublicKey();
            version = c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Exception e) { schluessel = null; }
    }

    File ablage() { return new File(c.getFilesDir(), "seite.upd"); }

    /** null, wenn die Datei nicht echt oder beschädigt ist. */
    Fassung pruefe(byte[] d) {
        try {
            int a = zeile(d, 0), b = zeile(d, a + 1);
            if (schluessel == null || a < 0 || b < 0) return null;
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initVerify(schluessel);
            s.update(d, a + 1, d.length - a - 1);
            if (!s.verify(Base64.decode(new String(d, 0, a, Planer.UTF8), Base64.DEFAULT))) return null;
            String[] k = new String(d, a + 1, b - a - 1, Planer.UTF8).split(" ");
            if (k.length != 3 || !k[0].equals("PLANER1")) return null;
            Fassung f = new Fassung();
            f.stand = Long.parseLong(k[1]);
            f.mindestens = Integer.parseInt(k[2]);
            f.seite = java.util.Arrays.copyOfRange(d, b + 1, d.length);
            return f;
        } catch (GeneralSecurityException | RuntimeException e) { return null; }
    }

    private static int zeile(byte[] d, int ab) {
        for (int i = ab; i < d.length && i < ab + 2000; i++) if (d[i] == '\n') return i;
        return -1;
    }

    private Fassung geladen() {
        if (!ablage().exists()) return null;
        Fassung f = null;
        try { f = pruefe(Planer.lies(new FileInputStream(ablage()))); } catch (IOException e) { /* unten: verwerfen */ }
        if (f != null && f.stand > eigen && f.mindestens <= version && f.stand > p.getLong("gesperrt", 0)) return f;
        ablage().delete();
        return null;
    }

    /** Die geladene Fassung oder null, wenn die aus der App gilt. Zählt mit, ob die Seite danach auch startet. */
    synchronized byte[] seite() {
        Fassung f = geladen();
        if (f == null) return null;
        int n = p.getInt("versuche", 0);
        if (n >= VERSUCHE) {
            p.edit().putLong("gesperrt", f.stand).putInt("versuche", 0).commit();
            ablage().delete();
            return null;
        }
        p.edit().putInt("versuche", n + 1).commit();
        return f.seite;
    }

    synchronized void bereit() { if (p.getInt("versuche", 0) != 0) p.edit().putInt("versuche", 0).commit(); }

    /** Fragt nach einer neuen Fassung und legt sie ab. Nicht im Hauptfaden aufrufen. */
    String hole() {
        HttpURLConnection h = null;
        try {
            h = (HttpURLConnection) new URL(quelle).openConnection();
            h.setConnectTimeout(10000);
            h.setReadTimeout(20000);
            h.setUseCaches(false);
            String marke = p.getString("marke", "");
            if (marke.startsWith(version + "|")) h.setRequestProperty("If-None-Match", marke.substring(marke.indexOf('|') + 1));
            int s = h.getResponseCode();
            if (s == 304) return AKTUELL;
            if (s != 200) return FEHLER;
            Fassung f;
            byte[] d;
            try (InputStream in = h.getInputStream()) {
                ByteArrayOutputStream o = new ByteArrayOutputStream();
                byte[] b = new byte[16384];
                for (int n; (n = in.read(b)) > 0; ) { o.write(b, 0, n); if (o.size() > MAX) return FEHLER; }
                d = o.toByteArray();
            }
            f = pruefe(d);
            if (f == null) return FEHLER;
            if (f.mindestens > version) return DATEI;
            synchronized (this) {
                Fassung jetzt = geladen();
                boolean neu = f.stand > Math.max(jetzt == null ? eigen : jetzt.stand, p.getLong("gesperrt", 0));
                if (neu) Planer.schreib(ablage(), d);
                String e = h.getHeaderField("ETag");
                SharedPreferences.Editor ed = p.edit().putString("marke", e == null ? "" : version + "|" + e);
                if (neu) ed.putInt("versuche", 0);
                ed.commit();
                return neu ? NEU : AKTUELL;
            }
        } catch (IOException e) { return OFFLINE; } finally { if (h != null) h.disconnect(); }
    }
}
