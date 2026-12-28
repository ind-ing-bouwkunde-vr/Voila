package be.voila.widget;

import static org.junit.Assert.*;
import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.io.FileOutputStream;
import java.time.*;
import java.util.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;

/** Draait tegen de Firestore-emulator met de echte firestore.rules van Voilà. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 34, qualifiers = "nl-w1280dp-h800dp-land-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class WidgetTest {
  static final String B = "http://127.0.0.1:8099/v1/projects/voila-8504c/databases/(default)/documents";
  final LocalDate D = LocalDate.now();
  Context c;

  static JSONObject v(Object o) throws Exception {
    if (o == null || o == JSONObject.NULL) return new JSONObject().put("nullValue", JSONObject.NULL);
    if (o instanceof Boolean) return new JSONObject().put("booleanValue", o);
    if (o instanceof Number) return new JSONObject().put("integerValue", o.toString());
    if (o instanceof JSONArray) { JSONArray a = new JSONArray(); for (int i = 0; i < ((JSONArray) o).length(); i++) a.put(v(((JSONArray) o).get(i))); return new JSONObject().put("arrayValue", new JSONObject().put("values", a)); }
    if (o instanceof JSONObject) return new JSONObject().put("mapValue", new JSONObject().put("fields", f((JSONObject) o)));
    return new JSONObject().put("stringValue", o.toString());
  }
  static JSONObject f(JSONObject o) throws Exception { JSONObject u = new JSONObject(); for (Iterator<String> i = o.keys(); i.hasNext();) { String k = i.next(); u.put(k, v(o.get(k))); } return u; }
  static void zet(String pad, String json) throws Exception { Api.http("POST", B + ":commit", "owner", "application/json", new JSONObject().put("writes", new JSONArray().put(new JSONObject().put("update", new JSONObject().put("name", B.substring(B.indexOf("projects")) + pad).put("fields", f(new JSONObject(json.replace('\'', '"'))))))).toString()); }
  JSONObject doc(String pad) throws Exception { return Api.velden(new JSONObject(Api.http("GET", B + pad, "owner", null, null))); }
  static String token(String uid) { Base64.Encoder e = Base64.getUrlEncoder().withoutPadding(); long n = System.currentTimeMillis() / 1000;
    return e.encodeToString("{\"alg\":\"none\",\"typ\":\"JWT\"}".getBytes()) + "." + e.encodeToString(("{\"sub\":\"" + uid + "\",\"user_id\":\"" + uid + "\",\"email\":\"" + uid + "@x.be\",\"iat\":" + n + ",\"exp\":" + (n + 3600) + ",\"aud\":\"voila-8504c\",\"iss\":\"https://securetoken.google.com/voila-8504c\"}").getBytes()) + "."; }
  void login(String uid) { Winkel.p(c).edit().clear().putString("uid", uid).putString("mail", "naam@voorbeeld.be").putString("refresh", "r").putString("token", token(uid)).putLong("tot", Long.MAX_VALUE).commit(); }

  @Before public void klaar() throws Exception {
    c = RuntimeEnvironment.getApplication(); Api.DOCS = B;
    try { Api.http("DELETE", "http://127.0.0.1:8099/emulator/v1/projects/voila-8504c/databases/(default)/documents", null, null, null); } catch (Api.Fout e) { throw e; }
    String i = "/users/ax/items/", d = "'date':'" + D + "'";
    zet("/users/ax", "{'cats':[{'id':'prive','name':'Privé','color':'#5f8f7a'},{'id':'school','name':'School','color':'#5b7fb8'},{'id':'weg','name':'Weg','color':'#000000'}],'hidden':['weg'],'study':{'subjects':[{'id':'v1','name':'Bruggenbouw','color':'#a85b7b'}],'tpl':{'0':[{'start':'00:00','end':'23:59'}]}}}");
    zet(i + "e1", "{'type':'event','ekind':'les','title':'Voorbije les','cal':'school'," + d + ",'start':'00:00','end':'00:01','repeat':'none'}");
    zet(i + "e2", "{'type':'event','ekind':'activiteit','title':'Koffie met een vriendin','cal':'prive'," + d + ",'start':'23:58','end':'23:59','repeat':'none'}");
    zet(i + "e3", "{'type':'event','ekind':'les','title':'Wekelijkse les','cal':'school','date':'" + D.minusDays(21) + "','start':'23:50','end':'23:59','repeat':'weekly','until':null,'skip':[]}");
    zet(i + "e4", "{'type':'event','ekind':'les','title':'Overgeslagen les','cal':'school','date':'" + D.minusDays(21) + "','start':'23:50','end':'23:59','repeat':'weekly','skip':['" + D + "']}");
    zet(i + "e5", "{'type':'event','ekind':'les','title':'Andere week','cal':'school','date':'" + D.minusDays(21) + "','start':'23:50','end':'23:59','repeat':'biweekly','skip':[]}");
    zet(i + "e6", "{'type':'event','ekind':'activiteit','title':'Verborgen','cal':'weg'," + d + ",'start':'','repeat':'none'}");
    zet(i + "e7", "{'type':'event','ekind':'examen','title':'Topografie II','cal':'school','date':'" + D.plusDays(9) + "','start':'09:00','end':'12:00','repeat':'none'}");
    zet(i + "s1", "{'type':'study','subject':'v1','what':'','cal':'school'," + d + ",'start':'00:00','end':'23:59','done':false,'created':1}");
    zet(i + "t1", "{'title':'Samenvatting hoofdstuk 3'," + d + ",'done':false,'doneAt':null,'important':false,'cal':'school','created':2,'order':2,'steps':['a']}");
    zet(i + "t2", "{'title':'Verslag masterproef nalezen en doorsturen naar de promotor','date':'" + D + "','done':false,'doneAt':null,'important':true,'cal':'school','created':3,'order':3}");
    zet(i + "t3", "{'title':'Boodschappen'," + d + ",'done':true,'doneAt':5,'important':false,'cal':'prive','created':1,'order':1}");
    zet(i + "t4", "{'title':'Mail beantwoorden','date':'" + D.minusDays(1) + "','done':false,'important':false,'cal':'prive','created':1,'order':1}");
    zet(i + "t5", "{'title':'Verslag CAE','date':null,'deadline':'" + D.plusDays(3) + "','done':false,'important':false,'cal':'school','created':1,'order':1}");
    zet(i + "t6", "{'title':'Al lang klaar','date':'" + D.minusDays(4) + "','deadline':'" + D.minusDays(3) + "','done':true,'cal':'school'}");
    zet("/calendars/k1", "{'name':'Samen','color':'#c0835a','members':['ax','iemand'],'owner':'iemand','invites':[]}");
    zet("/calendars/k1/items/g1", "{'title':'Gedeelde taak'," + d + ",'done':false,'cal':'k1','created':9,'order':9}");
    zet("/calendars/k2", "{'app':'londen','name':'Londen','members':['ax'],'owner':'ax','invites':[]}");
    zet("/calendars/k2/items/l1", "{'title':'Londen-item'," + d + ",'done':false,'cal':'k2'}");
    zet("/calendars/k3", "{'name':'Van iemand anders','members':['x'],'owner':'x','invites':[]}");
  }
  View maak(int b, int h) {
    Planning p = Winkel.p(c).contains("sync") ? new Planning(Winkel.staat(c), D, LocalTime.now().toString().substring(0, 5)) : null;
    float d = c.getResources().getDisplayMetrics().density;
    FrameLayout f = new FrameLayout(c); View w = VoilaWidget.maak(c, p, h, false).apply(c, f); f.addView(w);
    f.setBackgroundColor(0xFFFFF5F3);
    f.measure(View.MeasureSpec.makeMeasureSpec((int) (b * d), View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec((int) (h * d), View.MeasureSpec.EXACTLY));
    f.layout(0, 0, f.getMeasuredWidth(), f.getMeasuredHeight()); return f;
  }
  void beeld(View f, String n) throws Exception {
    Bitmap m = Bitmap.createBitmap(f.getWidth(), f.getHeight(), Bitmap.Config.ARGB_8888); f.draw(new Canvas(m));
    try (FileOutputStream o = new FileOutputStream("/tmp/w/test/" + n + ".png")) { m.compress(Bitmap.CompressFormat.PNG, 100, o); }
  }
  static List<String> teksten(View v) { List<String> l = new ArrayList<String>(); loop(v, l); return l; }
  static void loop(View v, List<String> l) { if (v.getVisibility() != View.VISIBLE) return; if (v instanceof TextView) l.add(((TextView) v).getText().toString()); if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) loop(((ViewGroup) v).getChildAt(i), l); }
  static View rijVan(View v, String t) {
    if (v instanceof TextView && t.equals(((TextView) v).getText().toString())) return (View) v.getParent();
    if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View r = rijVan(((ViewGroup) v).getChildAt(i), t); if (r != null) return r; }
    return null;
  }
  /** Alles moet binnen de widget vallen: de deadline mag niet weggeduwd worden. */
  static void past(View f) { View d = f.findViewById(R.id.deadline), t = f.findViewById(R.id.taken); assertTrue("deadline valt eraf", d.getBottom() <= f.getHeight()); assertTrue("taken over deadline", t.getBottom() <= d.getTop()); assertTrue(d.getHeight() > 60); }

  @Test public void toontDeJuisteDingen() throws Exception {
    login("ax"); assertTrue(Sync.nu(c));
    View f = maak(361, 495); beeld(f, "vol"); past(f); List<String> t = teksten(f); String s = t.toString();
    for (String x : new String[]{"Koffie met een vriendin", "Wekelijkse les", "Bruggenbouw", "Samenvatting hoofdstuk 3", "Gedeelde taak", "Verslag CAE", "over 3 dagen", "1 van 4 klaar"}) assertTrue(x + " ontbreekt in " + s, s.contains(x));
    for (String x : new String[]{"Voorbije", "Overgeslagen", "Andere week", "Verborgen", "Londen", "Al lang klaar"}) assertFalse(x, s.contains(x));
    assertTrue(t.indexOf("Verslag masterproef nalezen en doorsturen naar de promotor") < t.indexOf("Samenvatting hoofdstuk 3"));
    f = maak(361, 330); beeld(f, "klein"); past(f);
    for (int h = 240; h <= 800; h += 7) past(maak(361, h));
    for (int h = 170; h < 240; h += 7) assertTrue(maak(361, h).findViewById(R.id.taken).getBottom() <= h * 2);
    f = maak(361, 600); beeld(f, "groot"); past(f); assertTrue(teksten(f).contains("Boodschappen")); assertTrue(teksten(f).contains("gisteren"));
  }
  @Test public void vinktAfInVoila() throws Exception {
    login("ax"); Sync.nu(c);
    for (String[] x : new String[][]{{"Samenvatting hoofdstuk 3", "/users/ax/items/t1"}, {"Gedeelde taak", "/calendars/k1/items/g1"}}) {
      rijVan(maak(361, 600), x[0]).findViewById(R.id.vink).performClick();
      wacht(x[1], true);
      JSONObject d = doc(x[1]); assertEquals(x[0], d.getString("title")); assertTrue(d.getLong("doneAt") > 1e12);
      assertEquals(0, Winkel.wachtrij(c).length());
      rijVan(maak(361, 700), x[0]).findViewById(R.id.vink).performClick();
      wacht(x[1], false); assertTrue(doc(x[1]).isNull("doneAt"));
    }
    assertEquals("a", doc("/users/ax/items/t1").getJSONArray("steps").getString(0));
  }
  void wacht(String pad, boolean klaar) throws Exception {
    for (int i = 0; i < 80; i++) { Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); if (doc(pad).optBoolean("done") == klaar && Winkel.wachtrij(c).length() == 0) return; Thread.sleep(50); }
    fail("niet doorgestuurd: " + doc(pad));
  }
  @Test public void offlineBlijftBewaard() throws Exception {
    login("ax"); Sync.nu(c); Api.DOCS = "http://127.0.0.1:1/x";
    Winkel.vink(c, "t1", true); assertFalse(Sync.nu(c));
    View f = maak(361, 600); assertTrue(teksten(f).toString().contains("Offline, van ")); assertTrue(teksten(f).contains("2 van 4 klaar"));
    Api.DOCS = B; assertTrue(Sync.nu(c)); assertTrue(doc("/users/ax/items/t1").getBoolean("done"));
    // verwijderde taak blokkeert de wachtrij niet
    Winkel.vink(c, "t2", true); Api.http("DELETE", B + "/users/ax/items/t2", "owner", null, null); assertTrue(Sync.nu(c)); assertEquals(0, Winkel.wachtrij(c).length());
  }
  @Test public void deeltaken() throws Exception {
    String s1 = "/users/ax/items/s1", basis = "{'type':'study','subject':'v1','what':'','cal':'school','date':'" + D + "','start':'00:00','end':'23:59','done':false,'created':1,'steps':";
    zet(s1, basis + "[{'t':'Hoofdstuk 5','done':false},{'t':'Hoofdstuk 6','done':false}]}");
    login("ax"); assertTrue(Sync.nu(c)); View f = maak(361, 495); beeld(f, "stappen"); String t = teksten(f).toString();
    assertTrue(t, t.contains("Hoofdstuk 5") && t.contains("Hoofdstuk 6") && t.contains("0 van 2 klaar"));
    for (int h : new int[]{110, 180, 240, 300, 380, 600}) beeld(maak(361, h), "stappen" + h);
    // offline aftikken, en intussen in Voila een deeltaak toevoegen, verplaatsen en hernoemen
    Api.DOCS = "http://127.0.0.1:1/x"; Winkel.stap(c, "s1", 0, true); assertFalse(Sync.nu(c));
    assertTrue(teksten(maak(361, 495)).toString().contains("1 van 2 klaar"));
    Api.DOCS = B; zet(s1, basis + "[{'t':'Nieuw','done':false},{'t':'Hoofdstuk 5','done':false},{'t':'Hoofdstuk 6b','done':false}]}");
    assertTrue(Sync.nu(c)); JSONObject d = doc(s1); JSONArray st = d.getJSONArray("steps");
    assertEquals(3, st.length()); assertFalse(st.getJSONObject(0).getBoolean("done")); assertTrue(st.getJSONObject(1).getBoolean("done")); assertEquals("Hoofdstuk 6b", st.getJSONObject(2).getString("t")); assertFalse(d.getBoolean("done"));
    assertEquals("v1", d.getString("subject")); assertEquals(0, Winkel.wachtrij(c).length());
    // alles klaar = blok klaar, terug open = blok open
    Winkel.stap(c, "s1", 0, true); Winkel.stap(c, "s1", 2, true); assertTrue(Sync.nu(c)); d = doc(s1); assertTrue(d.getBoolean("done")); assertTrue(d.getLong("doneAt") > 0);
    Winkel.stap(c, "s1", 2, false); assertTrue(Sync.nu(c)); d = doc(s1); assertFalse(d.getBoolean("done")); assertTrue(d.isNull("doneAt"));
    // hele blok afvinken laat de deeltaken staan
    Winkel.vink(c, "s1", true); assertTrue(Sync.nu(c)); d = doc(s1); assertTrue(d.getBoolean("done")); assertFalse(d.getJSONArray("steps").getJSONObject(2).getBoolean("done"));
    // veel deeltaken: wat open staat eerst
    zet(s1, basis + "[{'t':'A','done':true},{'t':'B','done':false},{'t':'C','done':false},{'t':'D','done':false},{'t':'E','done':false},{'t':'F','done':false}]}");
    assertTrue(Sync.nu(c)); f = maak(361, 495); beeld(f, "veel"); t = teksten(f).toString(); assertTrue(t, t.contains("deeltaken in Voilà") && !t.contains("[A,") && !t.contains(", A,"));
  }
  @Test public void legeEnUitgelogdeStaat() throws Exception {
    beeld(maak(361, 495), "uit"); assertTrue(teksten(maak(361, 495)).toString().contains("inloggen") || teksten(maak(361, 495)).toString().contains("in te loggen"));
    login("nieuw"); assertTrue(Sync.nu(c)); View f = maak(361, 495); beeld(f, "leeg"); assertTrue(teksten(f).contains("Nog niets gepland vandaag."));
  }
  @Test public void tekenOpEchteWidget() throws Exception {
    login("ax"); Sync.nu(c);
    int id = Shadows.shadowOf(AppWidgetManager.getInstance(c)).createWidget(VoilaWidget.class, R.layout.widget);
    VoilaWidget.teken(c); assertNotNull(Shadows.shadowOf(AppWidgetManager.getInstance(c)).getViewFor(id));
  }
  @Test public void loginscherm() throws Exception {
    Activity a = Robolectric.buildActivity(LoginActivity.class).setup().get(); View v = a.getWindow().getDecorView();
    a.findViewById(R.id.hoofd).performClick(); assertTrue(((TextView) a.findViewById(R.id.fout)).getText().length() > 0);
    beeld(v, "login"); login("ax"); a = Robolectric.buildActivity(LoginActivity.class).setup().get(); beeld(a.getWindow().getDecorView(), "login2");
  }
}
