package app.meinplaner.planer;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Eine Nachricht kurz vor dem Bildschirmzeit-Ziel und eine beim Erreichen, auch wenn die App zu ist. */
public class Erinnerung extends BroadcastReceiver {
    static final int MINUTE = 60000;

    @Override public void onReceive(final Context c, Intent i) {
        final PendingResult r = goAsync();
        new Thread(new Runnable() { @Override public void run() { try { pruefe(c, true); } finally { if (r != null) r.finish(); } } }).start();
    }

    static SharedPreferences ablage(Context c) { return c.getSharedPreferences("schirm", Context.MODE_PRIVATE); }

    static void ziel(Context c, int minuten, boolean an) { ablage(c).edit().putInt("ziel", minuten).putBoolean("an", an).commit(); pruefe(c, false); }

    /** 30 Minuten vorher, bei kleinen Zielen nach zwei Dritteln der Zeit */
    static int vorher(int ziel) { return Math.max(ziel - 30, ziel * 2 / 3); }

    /** melden = false: Die App ist gerade offen und zeigt den Stand schon an. */
    static synchronized void pruefe(Context c, boolean melden) {
        SharedPreferences p = ablage(c);
        int ziel = p.getInt("ziel", 0);
        AlarmManager w = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        PendingIntent ich = PendingIntent.getBroadcast(c, 1, new Intent(c, Erinnerung.class), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        w.cancel(ich);
        if (ziel <= 0 || !p.getBoolean("an", false) || !Nutzung.erlaubt(c)) return;
        long jetzt = Nutzung.jetzt();
        int m = Nutzung.heute(c), stufe = m >= ziel ? 2 : m >= vorher(ziel) ? 1 : 0;
        String tag = Nutzung.tag(jetzt) + "/" + ziel;
        int war = tag.equals(p.getString("tag", "")) ? p.getInt("stufe", 0) : 0;
        if (stufe > war) {
            if (melden) zeig(c, stufe, m, ziel);
            p.edit().putString("tag", tag).putInt("stufe", stufe).commit();
        }
        stufe = Math.max(stufe, war);
        // Die Zeit kann nicht schneller wachsen als die Uhr: Vorher nachzusehen, wäre umsonst. RTC weckt das Handy nicht auf.
        long t = stufe == 2 ? Nutzung.beginn(-1) + (long) vorher(ziel) * MINUTE : jetzt + (long) Math.max(5, (stufe == 1 ? ziel : vorher(ziel)) - m) * MINUTE;
        w.setWindow(AlarmManager.RTC, t, 5 * MINUTE, ich);
    }

    static String dauer(int m) { return m < 60 ? m + " min" : m / 60 + " h" + (m % 60 > 0 ? " " + m % 60 + " min" : ""); }

    static void zeig(Context c, int stufe, int m, int ziel) {
        NotificationManager n = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Notification.Builder b;
        try { // Kanäle gibt es seit Android 8, die SDK zum Bauen ist älter
            Class<?> k = Class.forName("android.app.NotificationChannel");
            NotificationManager.class.getMethod("createNotificationChannel", k).invoke(n, k.getConstructor(String.class, CharSequence.class, int.class).newInstance("schirm", "Bildschirmzeit", 3));
            b = Notification.Builder.class.getConstructor(Context.class, String.class).newInstance(c, "schirm");
        } catch (ReflectiveOperationException e) { return; }
        int rest = ziel - m;
        String kopf = stufe == 2 ? "Dein Bildschirmzeit-Ziel ist erreicht" : "Noch " + (rest == 1 ? "1 Minute" : rest + " Minuten") + " bis zu deinem Ziel";
        b.setSmallIcon(c.getResources().getIdentifier("hinweis", "drawable", c.getPackageName())).setContentTitle(kopf)
            .setContentText("Heute " + dauer(m) + " Bildschirmzeit, höchstens " + dauer(ziel) + ".").setAutoCancel(true).setColor(0xffc8952b)
            .setContentIntent(PendingIntent.getActivity(c, 2, new Intent(c, Planer.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        n.notify(1, b.build());
    }
}
