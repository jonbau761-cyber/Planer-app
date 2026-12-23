package app.meinplaner.planer;
import static org.junit.Assert.*;
import com.sun.net.httpserver.HttpServer;
import java.io.*;
import java.net.InetSocketAddress;
import java.nio.file.*;
import java.security.*;
import java.util.Base64;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class) @Config(sdk = {26, 34, 35})
public class NachschubTest {
  static KeyPair paar, fremd; HttpServer s; volatile byte[] inhalt; volatile int status = 200; volatile String marke; int anfragen, unveraendert; Nachschub n;
  static final long JETZT = 4000000000L;
  @BeforeClass public static void schluessel() throws Exception { KeyPairGenerator g = KeyPairGenerator.getInstance("RSA"); g.initialize(2048); paar = g.generateKeyPair(); fremd = g.generateKeyPair(); }
  @Before public void auf() throws Exception {
    s = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    s.createContext("/", x -> { anfragen++; String e = x.getRequestHeaders().getFirst("If-None-Match"); if (marke != null) x.getResponseHeaders().set("ETag", marke);
      if (e != null && e.equals(marke)) { unveraendert++; x.sendResponseHeaders(304, -1); } else { x.sendResponseHeaders(status, inhalt.length); x.getResponseBody().write(inhalt); } x.close(); });
    s.start(); n = frisch();
  }
  @After public void zu() { s.stop(0); }
  Nachschub frisch() { Nachschub m = new Nachschub(RuntimeEnvironment.getApplication()); m.schluessel = paar.getPublic(); m.quelle = "http://127.0.0.1:" + s.getAddress().getPort() + "/planer.upd"; return m; }
  static byte[] paket(KeyPair k, long stand, int min, String seite) throws Exception {
    byte[] d = ("PLANER1 " + stand + " " + min + "\n" + seite).getBytes("UTF-8"); Signature u = Signature.getInstance("SHA256withRSA"); u.initSign(k.getPrivate()); u.update(d);
    ByteArrayOutputStream o = new ByteArrayOutputStream(); o.write((Base64.getEncoder().encodeToString(u.sign()) + "\n").getBytes("UTF-8")); o.write(d); return o.toByteArray();
  }
  String seite(Nachschub m) throws Exception { byte[] b = m.seite(); return b == null ? null : new String(b, "UTF-8"); }

  @Test public void nimmtNeueFassungUndBehaeltSie() throws Exception {
    assertNull(seite(n)); inhalt = paket(paar, JETZT, 3, "<b>neu ü\n2</b>"); marke = "W/\"a\"";
    assertEquals("neu", n.hole()); assertEquals("<b>neu ü\n2</b>", seite(n)); n.bereit(); assertEquals("<b>neu ü\n2</b>", seite(frisch()));
    assertEquals("aktuell", n.hole()); assertEquals("nicht noch einmal geladen", 1, unveraendert);
    inhalt = paket(paar, JETZT + 1, 3, "drei"); marke = "W/\"b\""; assertEquals("neu", n.hole()); assertEquals("drei", seite(n));
  }
  @Test public void lehntFalschesAb() throws Exception {
    inhalt = paket(fremd, JETZT, 3, "fremd"); assertEquals("fehler", n.hole());
    byte[] d = paket(paar, JETZT, 3, "echt"); d[d.length - 1] ^= 1; inhalt = d; assertEquals("fehler", n.hole());
    for (String x : new String[]{"", "<html>404</html>", "a\nb\nc", "\n\n"}) { inhalt = x.getBytes("UTF-8"); assertEquals(x, "fehler", n.hole()); }
    inhalt = paket(paar, 5, 3, "uralt"); assertEquals("aktuell", n.hole()); assertNull(seite(n)); assertFalse(n.ablage().exists());
  }
  @Test public void keinRueckschritt() throws Exception { inhalt = paket(paar, JETZT, 3, "b"); assertEquals("neu", n.hole()); inhalt = paket(paar, JETZT - 1, 3, "a"); assertEquals("aktuell", n.hole()); assertEquals("b", seite(n)); }
  @Test public void ohneNetzUndOhneDatei() throws Exception { inhalt = new byte[]{1}; status = 404; assertEquals("fehler", n.hole()); s.stop(0); assertEquals("offline", n.hole()); assertNull(seite(n)); }
  @Test public void brauchtNeueApp() throws Exception { inhalt = paket(paar, JETZT, 99, "x"); marke = "\"z\""; assertEquals("datei", n.hole()); assertEquals("fragt weiter", "datei", n.hole()); assertNull(seite(n)); }
  @Test public void kaputteFassungFliegtRaus() throws Exception {
    inhalt = paket(paar, JETZT, 3, "stürzt ab"); assertEquals("neu", n.hole());
    for (int i = 0; i < 3; i++) assertEquals("stürzt ab", seite(frisch())); assertNull(seite(frisch())); assertEquals("nicht noch einmal", "aktuell", frisch().hole()); assertNull(seite(frisch()));
    inhalt = paket(paar, JETZT + 9, 3, "repariert"); assertEquals("neu", n.hole()); for (int i = 0; i < 9; i++) { assertEquals("repariert", seite(frisch())); n.bereit(); }
  }
  @Test public void beschaedigteAblage() throws Exception { inhalt = paket(paar, JETZT, 3, "x"); n.hole(); Files.write(n.ablage().toPath(), new byte[]{1, 2, 3}); assertNull(seite(n)); assertEquals("neu", n.hole()); }
  @Test public void echteDateiPasstZurApp() throws Exception {
    Nachschub m = new Nachschub(RuntimeEnvironment.getApplication()); assertTrue(m.quelle.startsWith("https://raw.githubusercontent.com/")); assertEquals(6, m.version);
    byte[] d = Files.readAllBytes(Paths.get(System.getProperty("upd"))); Nachschub.Fassung f = m.pruefe(d); assertNotNull("Unterschrift passt zum Zertifikat in der App", f); assertTrue(new String(f.seite, "UTF-8").contains("Mein Planer")); assertTrue(f.mindestens <= m.version); assertEquals("auch 1.2 bekommt neue Seiten", 3, f.mindestens);
    d[d.length - 5] ^= 1; assertNull(m.pruefe(d));
  }
  @Test public void activityZeigtNeueFassung() throws Exception {
    Planer p = Robolectric.setupActivity(Planer.class); p.nachschub = n; inhalt = paket(paar, JETZT, 3, "NEU"); assertEquals("neu", n.hole()); p.neu = true;
    assertEquals("NEU", new String(Planer.lies(p.datei(android.net.Uri.parse("https://" + Planer.HOST + "/index.html")).getData()), "UTF-8")); assertFalse(p.neu);
    p.melde("neu", false); assertTrue(org.robolectric.Shadows.shadowOf(p.web).getLastEvaluatedJavascript().contains("appNeu(false)")); p.melde("aktuell", true); assertTrue(org.robolectric.Shadows.shadowOf(p.web).getLastEvaluatedJavascript().contains("appStand('aktuell')"));
  }
}
