package be.voila.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Praat rechtstreeks met Firebase (zelfde project en regels als Voilà). De sleutel is dezelfde als in config.js en niet geheim. */
final class Api {
  static final String KEY = "AIzaSyA24mpd0BwxDCCN2OCLhGefm_3_VkvlwK4";
  private static final String NAAM = "projects/voila-8504c/databases/(default)/documents";
  static String DOCS = "https://firestore.googleapis.com/v1/" + NAAM;
  static final class Fout extends Exception {
    final int code; final String naam;
    Fout(int code, String naam) { super(code + " " + naam); this.code = code; this.naam = naam; }
  }

  static String http(String methode, String url, String token, String type, String body) throws IOException, Fout {
    HttpURLConnection h = (HttpURLConnection) new URL(url).openConnection();
    try {
      h.setConnectTimeout(8000); h.setReadTimeout(12000);
      h.setRequestMethod(methode);
      if (token != null) h.setRequestProperty("Authorization", "Bearer " + token);
      if (body != null) { h.setDoOutput(true); h.setRequestProperty("Content-Type", type); h.getOutputStream().write(body.getBytes("UTF-8")); }
      int code = h.getResponseCode();
      InputStream in = code < 400 ? h.getInputStream() : h.getErrorStream();
      ByteArrayOutputStream uit = new ByteArrayOutputStream(); byte[] buf = new byte[16384];
      if (in != null) for (int n; (n = in.read(buf)) > 0;) uit.write(buf, 0, n);
      String t = uit.toString("UTF-8");
      if (code < 400) return t;
      String naam = "";
      try { naam = new JSONObject(t).getJSONObject("error").optString("message"); } catch (JSONException e) { /* geen JSON */ }
      throw new Fout(code, naam);
    } finally { h.disconnect(); }
  }
  static void inloggen(Context c, String mail, String wacht) throws Exception {
    JSONObject r = new JSONObject(http("POST", "https://identitytoolkit.googleapis.com/v1/accounts:signInWithPassword?key=" + KEY, null, "application/json",
        new JSONObject().put("email", mail).put("password", wacht).put("returnSecureToken", true).toString()));
    Winkel.uitloggen(c);
    Winkel.p(c).edit().putString("mail", mail).putString("uid", r.getString("localId")).putString("refresh", r.getString("refreshToken"))
        .putString("token", r.getString("idToken")).putLong("tot", System.currentTimeMillis() + 50 * 60000L).commit();
  }
  static synchronized String token(Context c) throws Exception {
    SharedPreferences p = Winkel.p(c);
    if (p.getLong("tot", 0) > System.currentTimeMillis()) return p.getString("token", "");
    String oud = p.getString("refresh", "");
    JSONObject r;
    try {
      r = new JSONObject(http("POST", "https://securetoken.googleapis.com/v1/token?key=" + KEY, null, "application/x-www-form-urlencoded",
          "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(oud, "UTF-8")));
    } catch (Fout f) {
      // wachtwoord gewijzigd of account weg: opnieuw laten inloggen (niet bij een tijdelijke storing)
      if (f.code == 400 && f.naam.matches("(TOKEN_EXPIRED|USER_DISABLED|USER_NOT_FOUND|INVALID_REFRESH_TOKEN).*")) Winkel.uitloggen(c);
      throw f;
    }
    if (!oud.equals(p.getString("refresh", ""))) throw new IOException("intussen uitgelogd");
    p.edit().putString("refresh", r.getString("refresh_token")).putString("token", r.getString("id_token")).putLong("tot", System.currentTimeMillis() + 50 * 60000L).commit();
    return r.getString("id_token");
  }

  // ---------- Firestore-waarden omzetten ----------
  static Object waarde(JSONObject v) throws JSONException {
    if (v.has("stringValue")) return v.getString("stringValue");
    if (v.has("booleanValue")) return v.getBoolean("booleanValue");
    if (v.has("integerValue")) return Long.parseLong(v.getString("integerValue"));
    if (v.has("doubleValue")) return v.optDouble("doubleValue", 0);
    if (v.has("mapValue")) return velden(v.getJSONObject("mapValue"));
    if (v.has("arrayValue")) {
      JSONArray uit = new JSONArray(), a = v.getJSONObject("arrayValue").optJSONArray("values");
      for (int i = 0; a != null && i < a.length(); i++) uit.put(waarde(a.getJSONObject(i)));
      return uit;
    }
    return JSONObject.NULL;
  }
  static JSONObject naar(Object o) throws JSONException {
    if (o == null || o == JSONObject.NULL) return new JSONObject().put("nullValue", JSONObject.NULL);
    if (o instanceof Boolean) return new JSONObject().put("booleanValue", o);
    if (o instanceof Long || o instanceof Integer) return new JSONObject().put("integerValue", o.toString());
    if (o instanceof Number) return new JSONObject().put("doubleValue", o);
    if (o instanceof JSONArray) { JSONArray a = (JSONArray) o, u = new JSONArray(); for (int i = 0; i < a.length(); i++) u.put(naar(a.get(i))); return new JSONObject().put("arrayValue", new JSONObject().put("values", u)); }
    if (o instanceof JSONObject) { JSONObject m = (JSONObject) o, u = new JSONObject(); for (Iterator<String> it = m.keys(); it.hasNext();) { String k = it.next(); u.put(k, naar(m.get(k))); } return new JSONObject().put("mapValue", new JSONObject().put("fields", u)); }
    return new JSONObject().put("stringValue", o.toString());
  }
  static JSONObject velden(JSONObject doc) throws JSONException {
    JSONObject uit = new JSONObject(), f = doc.optJSONObject("fields");
    if (f != null) for (Iterator<String> it = f.keys(); it.hasNext();) { String k = it.next(); uit.put(k, waarde(f.getJSONObject(k))); }
    return uit;
  }
  private static JSONObject filter(String veld, String op, Object... w) throws JSONException {
    JSONArray a = new JSONArray();
    for (Object x : w) a.put(x instanceof Boolean ? new JSONObject().put("booleanValue", x) : new JSONObject().put("stringValue", x));
    return new JSONObject().put("fieldFilter", new JSONObject().put("field", new JSONObject().put("fieldPath", veld)).put("op", op)
        .put("value", op.equals("IN") ? new JSONObject().put("arrayValue", new JSONObject().put("values", a)) : a.get(0)));
  }
  private static List<JSONObject> zoek(String ouder, String coll, JSONObject filter, String token) throws Exception {
    JSONObject q = new JSONObject().put("structuredQuery", new JSONObject().put("from", new JSONArray().put(new JSONObject().put("collectionId", coll))).put("where", filter));
    JSONArray r = new JSONArray(http("POST", DOCS + ouder + ":runQuery", token, "application/json", q.toString()));
    List<JSONObject> uit = new ArrayList<JSONObject>();
    for (int i = 0; i < r.length(); i++) {
      JSONObject d = r.getJSONObject(i).optJSONObject("document");
      if (d == null) continue;
      String n = d.getString("name"); uit.add(velden(d).put("id", n.substring(n.lastIndexOf('/') + 1)));
    }
    return uit;
  }
  static String pad(String uid, String loc) { return loc.isEmpty() || loc.equals("me") ? "/users/" + uid : "/calendars/" + loc; }

  static void vink(Context c, String uid, String id, JSONObject x) throws Exception {
    String pad = pad(uid, x.optString("loc")) + "/items/" + id;
    JSONObject t = new JSONObject(), voorwaarde = new JSONObject().put("exists", true); JSONArray velden = new JSONArray();
    if (x.has("stap")) { // de lijst met deeltaken kan enkel in haar geheel weggeschreven worden: vertrek van de nieuwste versie
      JSONObject d = new JSONObject(http("GET", DOCS + pad, token(c), null, null)); t = velden(d);
      voorwaarde = new JSONObject().put("updateTime", d.getString("updateTime")); if (t.has("steps")) velden.put("steps");
    }
    Winkel.verwerk(t, x);
    if (x.has("done")) velden.put("done").put("doneAt");
    if (velden.length() == 0) return;
    JSONObject f = new JSONObject();
    for (int i = 0; i < velden.length(); i++) f.put(velden.getString(i), naar(t.opt(velden.getString(i))));
    JSONObject schrijf = new JSONObject().put("update", new JSONObject().put("name", NAAM + pad).put("fields", f))
        .put("updateMask", new JSONObject().put("fieldPaths", velden)).put("currentDocument", voorwaarde);
    http("POST", DOCS + ":commit", token(c), "application/json", new JSONObject().put("writes", new JSONArray().put(schrijf)).toString());
  }
  /** Haalt enkel op wat de widget nodig heeft, zodat het gratis Firebase-tegoed niet opraakt. */
  static JSONObject ophalen(Context c, final String uid) throws Exception {
    final String t = token(c);
    JSONObject inst;
    try { inst = velden(new JSONObject(http("GET", DOCS + "/users/" + uid, t, null, null))); } catch (Fout f) { if (f.code != 404) throw f; inst = new JSONObject(); }
    JSONObject shared = new JSONObject();
    final List<String> plaatsen = new ArrayList<String>(); plaatsen.add("me");
    for (JSONObject k : zoek("", "calendars", filter("members", "ARRAY_CONTAINS", uid), t))
      if (!"londen".equals(Planning.s(k, "app")) && !"reis".equals(Planning.s(k, "app")) && !"planner".equals(Planning.s(k, "app"))) { shared.put(k.getString("id"), new JSONObject().put("name", Planning.s(k, "name")).put("color", Planning.s(k, "color"))); plaatsen.add(k.getString("id")); }
    LocalDate d = LocalDate.now();
    JSONObject[] filters = {filter("date", "IN", d.toString(), d.plusDays(1).toString()), filter("done", "EQUAL", false),
        filter("repeat", "IN", "weekly", "biweekly"), filter("ekind", "EQUAL", "examen")};
    ExecutorService ex = Executors.newFixedThreadPool(4);
    JSONObject items = new JSONObject();
    try {
      List<Future<List<JSONObject>>> werk = new ArrayList<Future<List<JSONObject>>>(); List<String> van = new ArrayList<String>();
      for (final String loc : plaatsen) for (final JSONObject f : filters) {
        van.add(loc);
        werk.add(ex.submit(new Callable<List<JSONObject>>() { public List<JSONObject> call() throws Exception { return zoek(pad(uid, loc), "items", f, t); } }));
      }
      for (int i = 0; i < werk.size(); i++) for (JSONObject o : werk.get(i).get()) items.put(o.getString("id"), o.put("_loc", van.get(i)));
    } finally { ex.shutdownNow(); }
    return new JSONObject().put("settings", inst).put("shared", shared).put("items", items);
  }
}
