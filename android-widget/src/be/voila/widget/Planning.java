package be.voila.widget;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;

/** Bepaalt wat er vandaag in de widget staat. Zelfde regels als widget.html, zonder Android-code. */
final class Planning {
  static final class Rij {
    String id, titel, tijd = "", tag = "", kleur = "#8E4459";
    boolean klaar, belangrijk, examen;
    int stap = -1;                                   // deeltaak: plaats in steps van het blok met dit id
    final List<Rij> stappen = new ArrayList<Rij>();  // deeltaken van een studieblok
  }
  final List<Rij> events = new ArrayList<Rij>(), open = new ArrayList<Rij>(), laat = new ArrayList<Rij>(), klaar = new ArrayList<Rij>();
  Rij studie;            // huidig of volgend studieblok (id == null: enkel vakken van de dag)
  Rij deadline;          // titel, tag = aantal dagen
  int deadlineDagen, deadlinesMeer;

  private static final String STD = "[{\"start\":\"09:00\",\"end\":\"10:30\"},{\"start\":\"10:45\",\"end\":\"12:15\"},{\"start\":\"13:15\",\"end\":\"14:45\"},{\"start\":\"15:00\",\"end\":\"16:30\"}]";
  private static final String STD_CATS = "[{\"id\":\"prive\",\"name\":\"Privé\",\"color\":\"#5f8f7a\"},{\"id\":\"school\",\"name\":\"School\",\"color\":\"#5b7fb8\"},{\"id\":\"werk\",\"name\":\"Werk\",\"color\":\"#c0835a\"}]";

  private final JSONObject shared;
  private final JSONArray cats, hidden;

  static String s(JSONObject o, String k) { return o == null || o.isNull(k) ? "" : o.optString(k, ""); }
  private static boolean isEvent(JSONObject t) { return "event".equals(s(t, "type")) || "les".equals(s(t, "kind")); }
  private static String cal(JSONObject t) {
    String c = s(t, "cal");
    return c.isEmpty() && "les".equals(s(t, "kind")) && !"event".equals(s(t, "type")) ? "school" : c;
  }
  private static boolean isExamen(JSONObject t) { return "examen".equals(s(t, "ekind")); }
  private JSONObject cat(String id) {
    for (int i = 0; i < cats.length(); i++) { JSONObject c = cats.optJSONObject(i); if (c != null && id.equals(s(c, "id"))) return c; }
    return shared.optJSONObject(id);
  }
  private boolean zichtbaar(JSONObject t) {
    String c = cal(t), k = c.isEmpty() ? "prive" : c;
    for (int i = 0; i < hidden.length(); i++) if (k.equals(hidden.optString(i))) return false;
    return c.isEmpty() || cat(k) != null;
  }
  static LocalDate datum(String d) { try { return LocalDate.parse(d); } catch (RuntimeException e) { return null; } }
  static boolean valtOp(JSONObject e, LocalDate dag) {
    LocalDate b = datum(s(e, "date"));
    if (b == null) return false;
    String rep = s(e, "repeat"), d = dag.toString();
    if (rep.isEmpty() || rep.equals("none")) return b.equals(dag);
    if (dag.isBefore(b) || (!s(e, "until").isEmpty() && d.compareTo(s(e, "until")) > 0)) return false;
    JSONArray skip = e.optJSONArray("skip");
    if (skip != null) for (int i = 0; i < skip.length(); i++) if (d.equals(skip.optString(i))) return false;
    return ChronoUnit.DAYS.between(b, dag) % (rep.equals("biweekly") ? 14 : 7) == 0;
  }
  private static Comparator<JSONObject> op(final String veld) {
    return new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) { return s(a, veld).compareTo(s(b, veld)); } };
  }
  private static double volgorde(JSONObject t) { double o = t.optDouble("order", 0); return o != 0 && !Double.isNaN(o) ? o : t.optDouble("created", 0); }

  Planning(JSONObject staat, LocalDate dag, String nu) {
    JSONObject inst = staat.optJSONObject("settings"); if (inst == null) inst = new JSONObject();
    JSONObject sh = staat.optJSONObject("shared"); shared = sh == null ? new JSONObject() : sh;
    JSONArray c = inst.optJSONArray("cats"); if (c == null || c.length() == 0) c = lijst(STD_CATS); cats = c;
    JSONArray h = inst.optJSONArray("hidden"); hidden = h == null ? new JSONArray() : h;
    JSONObject items = staat.optJSONObject("items"); if (items == null) items = new JSONObject();
    String d = dag.toString();
    List<JSONObject> ev = new ArrayList<JSONObject>(), op_ = new ArrayList<JSONObject>(), lt = new ArrayList<JSONObject>(), kl = new ArrayList<JSONObject>(), st = new ArrayList<JSONObject>();
    List<Object[]> dl = new ArrayList<Object[]>();
    JSONObject dagplan = null;
    for (Iterator<String> it = items.keys(); it.hasNext();) {
      JSONObject t = items.optJSONObject(it.next());
      if (t == null) continue;
      String type = s(t, "type");
      if ("study".equals(type)) { if (d.equals(s(t, "date")) && !t.optBoolean("done")) st.add(t); continue; }
      if ("studyday".equals(type)) { if (d.equals(s(t, "date"))) dagplan = t; continue; }
      if (isEvent(t)) {
        if (!zichtbaar(t)) continue;
        if (valtOp(t, dag)) ev.add(t);
        if (isExamen(t)) for (int i = 0; i < 120; i++) {
          LocalDate x = dag.plusDays(i);
          String rep = s(t, "repeat");
          if (rep.isEmpty() || rep.equals("none")) { LocalDate b = datum(s(t, "date")); if (b != null && !b.isBefore(dag)) dl.add(new Object[]{b, t}); break; }
          if (valtOp(t, x)) { dl.add(new Object[]{x, t}); break; }
        }
        continue;
      }
      if (!type.isEmpty() || !zichtbaar(t)) continue;
      boolean k = t.optBoolean("done"); String td = s(t, "date");
      if (td.equals(d)) (k ? kl : op_).add(t);
      else if (!k && !td.isEmpty() && td.compareTo(d) < 0) lt.add(t);
      LocalDate dd = datum(s(t, "deadline"));
      if (!k && dd != null) dl.add(new Object[]{dd, t});
    }
    Collections.sort(ev, op("start"));
    for (JSONObject e : ev) {
      if (!s(e, "end").isEmpty() && !s(e, "start").isEmpty() && s(e, "end").compareTo(nu) <= 0) continue;
      Rij r = rij(e); r.tijd = s(e, "start").isEmpty() ? "Hele dag" : s(e, "start") + (s(e, "end").isEmpty() ? "" : "–" + s(e, "end"));
      r.examen = isExamen(e); JSONObject ca = cat(cal(e).isEmpty() ? "prive" : cal(e)); r.kleur = ca == null ? "#6f7680" : s(ca, "color"); events.add(r);
    }
    Collections.sort(op_, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) {
      int i = Boolean.compare(b.optBoolean("important"), a.optBoolean("important")); return i != 0 ? i : Double.compare(volgorde(a), volgorde(b)); } });
    for (JSONObject t : op_) open.add(rij(t));
    Collections.sort(lt, op("date"));
    for (JSONObject t : lt) { Rij r = rij(t); LocalDate b = datum(s(t, "date")); r.tag = b == null ? "" : ChronoUnit.DAYS.between(b, dag) == 1 ? "gisteren" : b.getDayOfMonth() + " " + Tekst.MND[b.getMonthValue() - 1]; laat.add(r); }
    Collections.sort(kl, new Comparator<JSONObject>() { public int compare(JSONObject a, JSONObject b) { return Double.compare(b.optDouble("doneAt", 0), a.optDouble("doneAt", 0)); } });
    for (JSONObject t : kl) klaar.add(rij(t));
    Collections.sort(dl, new Comparator<Object[]>() { public int compare(Object[] a, Object[] b) { return ((LocalDate) a[0]).compareTo((LocalDate) b[0]); } });
    if (!dl.isEmpty()) {
      JSONObject t = (JSONObject) dl.get(0)[1]; deadline = rij(t); deadline.examen = isExamen(t) && isEvent(t);
      deadlineDagen = (int) ChronoUnit.DAYS.between(dag, (LocalDate) dl.get(0)[0]); deadlinesMeer = dl.size() - 1;
    }
    studie(inst.optJSONObject("study"), st, dagplan, dag, nu);
  }
  private void studie(JSONObject study, List<JSONObject> blokken, JSONObject dagplan, LocalDate dag, String nu) {
    JSONArray vakken = study == null ? null : study.optJSONArray("subjects");
    Collections.sort(blokken, op("start"));
    for (JSONObject b : blokken) {
      if (!s(b, "end").isEmpty() && s(b, "end").compareTo(nu) <= 0) continue;
      studie = rij(b); JSONObject v = vak(vakken, s(b, "subject"));
      studie.titel = !s(b, "what").isEmpty() ? s(b, "what") : v == null ? "Studeren" : s(v, "name");
      if (v != null && !s(v, "color").isEmpty()) studie.kleur = s(v, "color");
      studie.tijd = (s(b, "start").compareTo(nu) <= 0 ? "Nu studeren" : "Volgend studieblok") + ", " + s(b, "start") + "–" + s(b, "end");
      JSONArray st = b.optJSONArray("steps"); int af = 0;
      for (int i = 0; st != null && i < st.length(); i++) {
        JSONObject x = st.optJSONObject(i); if (x == null) continue;
        Rij r = new Rij(); r.id = studie.id; r.stap = i; r.titel = s(x, "t"); r.klaar = x.optBoolean("done"); studie.stappen.add(r); if (r.klaar) af++;
      }
      if (!studie.stappen.isEmpty()) studie.tijd += ", " + af + " van " + studie.stappen.size() + " klaar";
      return;
    }
    JSONArray vs = dagplan == null ? null : dagplan.optJSONArray("subjects");
    if (vs == null || vs.length() == 0) return;
    JSONObject over = study == null ? null : study.optJSONObject("over"), tpl = study == null ? null : study.optJSONObject("tpl");
    int wd = dag.getDayOfWeek().getValue() - 1;
    JSONArray uren = over == null ? null : over.optJSONArray(dag.toString());
    if (uren == null && tpl != null) uren = tpl.optJSONArray("" + wd);
    if (uren == null && tpl == null) uren = lijst(wd < 5 ? STD : wd == 5 ? "[{\"start\":\"09:30\",\"end\":\"11:00\"},{\"start\":\"11:15\",\"end\":\"12:45\"}]" : "[]");
    boolean nog = false;
    for (int i = 0; uren != null && i < uren.length(); i++) if (s(uren.optJSONObject(i), "end").compareTo(nu) > 0) nog = true;
    if (!nog) return;
    StringBuilder n = new StringBuilder(); studie = new Rij(); studie.tijd = "Vandaag studeer je";
    for (int i = 0; i < vs.length(); i++) {
      JSONObject v = vak(vakken, vs.optString(i));
      if (i == 0 && v != null && !s(v, "color").isEmpty()) studie.kleur = s(v, "color");
      n.append(i > 0 ? ", " : "").append(v == null ? "Studeren" : s(v, "name"));
    }
    studie.titel = n.toString();
  }
  private static JSONObject vak(JSONArray a, String id) {
    for (int i = 0; a != null && i < a.length(); i++) if (id.equals(s(a.optJSONObject(i), "id"))) return a.optJSONObject(i);
    return null;
  }
  private static JSONArray lijst(String j) { try { return new JSONArray(j); } catch (org.json.JSONException e) { throw new IllegalStateException(e); } }
  private static Rij rij(JSONObject t) {
    Rij r = new Rij(); r.id = s(t, "id"); r.titel = s(t, "title"); r.klaar = t.optBoolean("done"); r.belangrijk = t.optBoolean("important"); return r;
  }
}
