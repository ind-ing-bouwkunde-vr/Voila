package be.voila.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Iterator;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** Bewaart de login, de laatst opgehaalde planning en afgevinkte taken die nog doorgestuurd moeten worden. */
final class Winkel {
  private static final Object SLOT = new Object();
  static SharedPreferences p(Context c) { return c.getSharedPreferences("voila", Context.MODE_PRIVATE); }
  static boolean ingelogd(Context c) { return p(c).contains("refresh"); }
  private static JSONObject lees(Context c, String k) { try { return new JSONObject(p(c).getString(k, "{}")); } catch (JSONException e) { return new JSONObject(); } }

  static JSONObject wachtrij(Context c) { synchronized (SLOT) { return lees(c, "wacht"); } }

  /** De planning zoals ze getoond moet worden: opgehaalde gegevens + wat hier al afgevinkt is. */
  static JSONObject staat(Context c) {
    synchronized (SLOT) {
      JSONObject st = lees(c, "staat"), w = lees(c, "wacht"), items = st.optJSONObject("items");
      for (Iterator<String> it = w.keys(); items != null && it.hasNext();) {
        String id = it.next(); JSONObject t = items.optJSONObject(id), x = w.optJSONObject(id);
        if (t != null && x != null) try { verwerk(t, x); } catch (JSONException e) { throw new IllegalStateException(e); }
      }
      return st;
    }
  }
  static void bewaar(Context c, JSONObject staat, String uid) {
    synchronized (SLOT) {
      // intussen uitgelogd of ander account: niets meer bewaren
      if (!uid.equals(p(c).getString("uid", ""))) return;
      p(c).edit().putString("staat", staat.toString()).putLong("sync", System.currentTimeMillis()).putBoolean("fout", false).commit();
    }
  }
  static void vink(Context c, String id, boolean klaar) {
    synchronized (SLOT) {
      JSONObject items = lees(c, "staat").optJSONObject("items"), t = items == null ? null : items.optJSONObject(id);
      if (t == null) return;
      JSONObject w = lees(c, "wacht");
      try {
        JSONObject x = w.optJSONObject(id); if (x == null) x = new JSONObject(); x.remove("auto");
        w.put(id, x.put("loc", Planning.s(t, "_loc")).put("done", klaar).put("doneAt", klaar ? System.currentTimeMillis() : JSONObject.NULL).put("nr", System.nanoTime()));
      } catch (JSONException e) { throw new IllegalStateException(e); }
      p(c).edit().putString("wacht", w.toString()).commit();
    }
  }
  /** Een deeltaak van een studieblok afvinken. Zelfde regel als in Voilà: alle deeltaken klaar = blok klaar. */
  static void stap(Context c, String id, int i, boolean klaar) {
    synchronized (SLOT) {
      JSONObject items = staat(c).optJSONObject("items"), t = items == null ? null : items.optJSONObject(id);
      JSONArray st = t == null ? null : t.optJSONArray("steps"); JSONObject s = st == null ? null : st.optJSONObject(i);
      if (s == null) return;
      JSONObject w = lees(c, "wacht"), x = w.optJSONObject(id);
      try {
        if (x == null) x = new JSONObject();
        JSONObject stap = x.optJSONObject("stap"); if (stap == null) stap = new JSONObject();
        boolean was = alles(st); s.put("done", klaar); boolean nu = alles(st);
        stap.put("" + i, new JSONObject().put("t", Planning.s(s, "t")).put("done", klaar));
        x.put("loc", Planning.s(t, "_loc")).put("stap", stap).put("nr", System.nanoTime());
        if (was || nu) x.put("auto", true).put("done", nu).put("doneAt", nu ? System.currentTimeMillis() : JSONObject.NULL);
      } catch (JSONException e) { throw new IllegalStateException(e); }
      try { w.put(id, x); } catch (JSONException e) { throw new IllegalStateException(e); }
      p(c).edit().putString("wacht", w.toString()).commit();
    }
  }
  static boolean alles(JSONArray st) {
    for (int i = 0; st != null && i < st.length(); i++) { JSONObject s = st.optJSONObject(i); if (s == null || !s.optBoolean("done")) return false; }
    return st != null && st.length() > 0;
  }
  /** Verwerkt wat er in de widget aangetikt is in een taak of studieblok. De deeltaken kunnen intussen in Voilà gewijzigd zijn, daarom telt ook de tekst. */
  static void verwerk(JSONObject t, JSONObject x) throws JSONException {
    JSONObject stap = x.optJSONObject("stap"); JSONArray st = t.optJSONArray("steps");
    for (Iterator<String> it = stap == null || st == null ? null : stap.keys(); it != null && it.hasNext();) {
      String k = it.next(); JSONObject y = stap.getJSONObject(k), doel = st.optJSONObject(Integer.parseInt(k)); String tekst = Planning.s(y, "t");
      if (doel == null || !tekst.equals(Planning.s(doel, "t"))) { doel = null; for (int i = 0; i < st.length() && doel == null; i++) if (tekst.equals(Planning.s(st.optJSONObject(i), "t"))) doel = st.optJSONObject(i); }
      if (doel != null) doel.put("done", y.optBoolean("done"));
    }
    if (!x.has("done")) return;
    boolean klaar = x.optBoolean("done") && (!x.optBoolean("auto") || alles(st));
    t.put("done", klaar).put("doneAt", klaar ? x.opt("doneAt") : JSONObject.NULL);
  }
  /** Doorgestuurd: in de planning verwerken en uit de wachtrij halen, tenzij er intussen opnieuw getikt is. */
  static void verstuurd(Context c, String id, long nr) {
    synchronized (SLOT) {
      JSONObject w = lees(c, "wacht"), x = w.optJSONObject(id);
      if (x == null || x.optLong("nr") != nr) return;
      JSONObject st = lees(c, "staat"), items = st.optJSONObject("items"), t = items == null ? null : items.optJSONObject(id);
      try { if (t != null) verwerk(t, x); } catch (JSONException e) { throw new IllegalStateException(e); }
      w.remove(id);
      p(c).edit().putString("wacht", w.toString()).putString("staat", st.toString()).commit();
    }
  }
  static void uitloggen(Context c) { synchronized (SLOT) { p(c).edit().clear().commit(); } }
}
