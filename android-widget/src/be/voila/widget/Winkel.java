package be.voila.widget;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.Iterator;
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
        if (t != null && x != null) try { t.put("done", x.optBoolean("done")); t.put("doneAt", x.opt("doneAt")); } catch (JSONException e) { throw new IllegalStateException(e); }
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
        w.put(id, new JSONObject().put("loc", Planning.s(t, "_loc")).put("done", klaar).put("doneAt", klaar ? System.currentTimeMillis() : JSONObject.NULL).put("nr", System.nanoTime()));
      } catch (JSONException e) { throw new IllegalStateException(e); }
      p(c).edit().putString("wacht", w.toString()).commit();
    }
  }
  /** Doorgestuurd: in de planning verwerken en uit de wachtrij halen, tenzij er intussen opnieuw getikt is. */
  static void verstuurd(Context c, String id, long nr) {
    synchronized (SLOT) {
      JSONObject w = lees(c, "wacht"), x = w.optJSONObject(id);
      if (x == null || x.optLong("nr") != nr) return;
      JSONObject st = lees(c, "staat"), items = st.optJSONObject("items"), t = items == null ? null : items.optJSONObject(id);
      try { if (t != null) t.put("done", x.optBoolean("done")).put("doneAt", x.opt("doneAt")); } catch (JSONException e) { throw new IllegalStateException(e); }
      w.remove(id);
      p(c).edit().putString("wacht", w.toString()).putString("staat", st.toString()).commit();
    }
  }
  static void uitloggen(Context c) { synchronized (SLOT) { p(c).edit().clear().commit(); } }
}
