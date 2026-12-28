package be.voila.widget;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableString;
import android.text.style.StrikethroughSpan;
import android.text.style.StyleSpan;
import android.util.SizeF;
import android.view.View;
import android.widget.RemoteViews;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class VoilaWidget extends AppWidgetProvider {
  private static final DateTimeFormatter UUR = DateTimeFormatter.ofPattern("HH:mm");

  @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { teken(c); if (Winkel.ingelogd(c)) SyncJob.plan(c); }
  @Override public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle o) { teken(c); }
  @Override public void onDisabled(Context c) { SyncJob.stop(c); }

  static void teken(Context c) { teken(c, false); }
  static void teken(Context c, boolean bezig) {
    AppWidgetManager m = AppWidgetManager.getInstance(c);
    Planning p = Winkel.p(c).contains("sync") ? new Planning(Winkel.staat(c), LocalDate.now(), LocalTime.now().format(UUR)) : null;
    for (int id : m.getAppWidgetIds(new ComponentName(c, VoilaWidget.class))) {
      Bundle o = m.getAppWidgetOptions(id);
      List<SizeF> maten = o.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES);
      if (maten == null || maten.isEmpty()) {
        maten = new ArrayList<SizeF>();
        maten.add(new SizeF(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 340), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 440)));
      }
      Map<SizeF, RemoteViews> per = new HashMap<SizeF, RemoteViews>();
      for (SizeF s : maten) per.put(s, maak(c, p, s.getHeight(), bezig));
      m.updateAppWidget(id, new RemoteViews(per));
    }
  }

  // ---------- opbouw ----------
  static RemoteViews maak(Context c, Planning p, float hoogte, boolean bezig) {
    RemoteViews w = new RemoteViews(c.getPackageName(), R.layout.widget);
    LocalDate dag = LocalDate.now();
    w.setImageViewBitmap(R.id.datum, titel(c, Tekst.dag(dag)));
    w.setContentDescription(R.id.datum, Tekst.dag(dag));
    w.removeAllViews(R.id.boven); w.removeAllViews(R.id.taken);
    w.setOnClickPendingIntent(R.id.ververs, actie(c, Acties.VERVERS, "", false));
    if (!Winkel.ingelogd(c)) {
      w.setViewVisibility(R.id.ververs, View.GONE);
      w.addView(R.id.taken, tekst(c, "Tik hier om in te loggen met je Voilà-account."));
      w.setOnClickPendingIntent(R.id.wortel, PendingIntent.getActivity(c, 0, new Intent(c, LoginActivity.class), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT));
      return w;
    }
    w.setOnClickPendingIntent(R.id.wortel, voila(c, "vandaag"));
    long sync = Winkel.p(c).getLong("sync", 0);
    boolean fout = Winkel.p(c).getBoolean("fout", false);
    String uur = sync == 0 ? "" : Instant.ofEpochMilli(sync).atZone(ZoneId.systemDefault()).format(UUR);
    w.setTextViewText(R.id.status, bezig ? "Even laden…" : fout ? (uur.isEmpty() ? "Geen verbinding" : "Offline, van " + uur) : uur);
    if (p == null) { w.addView(R.id.taken, tekst(c, fout ? "Je planning kon niet geladen worden. Tik rechtsboven om opnieuw te proberen." : "Je planning wordt geladen…")); return w; }

    float fs = Math.max(1f, c.getResources().getConfiguration().fontScale);
    float vrij = hoogte - 44 - 12;                             // kop + binnenmarge van de takenkaart
    boolean dl = p.deadline != null && hoogte >= 240 * fs;     // in een kleine widget gaan je taken voor
    if (dl) vrij -= 8 + Math.max(54, 40 * fs + 14);
    float hKop = Math.max(26, 18 * fs), hEv = Math.max(30, 21 * fs), hTaak = Math.max(40, 21 * fs), hTekst = Math.max(32, 20 * fs);

    // agenda en studieblok, enkel als er ook nog minstens een taak bij past
    float minTaken = hKop + hTaak + hTekst;
    boolean studie = p.studie != null && vrij - 20 - Math.max(46, 40 * fs) >= minTaken;
    boolean agenda = !p.events.isEmpty() && vrij - 20 - (studie ? Math.max(46, 40 * fs) : 0) - hKop - hEv - hTekst >= minTaken;
    if (studie || agenda) {
      w.setViewVisibility(R.id.boven, View.VISIBLE);
      vrij -= 20;
      if (studie) { w.addView(R.id.boven, studie(c, p.studie)); vrij -= Math.max(46, 40 * fs);
        // deeltaken, met plaats over voor minstens een taak en een activiteit
        List<Planning.Rij> st = p.studie.stappen; float hStap = Math.max(34, 20 * fs), ruimte = vrij - minTaken - (p.events.isEmpty() ? 0 : hKop + hEv + hTekst);
        int n = ruimte < hStap + (st.size() > 1 ? hTekst : 0) ? 0 : passen(st.size(), ruimte, hStap, hTekst);
        if (n > 0 && n < st.size()) { // niet alles past: wat nog open staat eerst
          List<Planning.Rij> s = new ArrayList<Planning.Rij>(); for (Planning.Rij r : st) if (!r.klaar) s.add(r); for (Planning.Rij r : st) if (r.klaar) s.add(r); st = s;
        }
        for (int i = 0; i < n; i++) w.addView(R.id.boven, rij(c, st.get(i), R.layout.rij_stap));
        vrij -= n * hStap;
        if (n > 0 && n < st.size()) { w.addView(R.id.boven, tekst(c, "+ " + (st.size() - n) + (st.size() - n == 1 ? " deeltaak" : " deeltaken") + " in Voilà")); vrij -= hTekst; }
      }
      if (agenda) {
        w.addView(R.id.boven, kop(c, "In je agenda", "")); vrij -= hKop;
        int nTaken = Math.min(3, Math.max(1, p.open.size() + p.laat.size()));
        int n = passen(p.events.size(), Math.max(hEv, vrij - hKop - nTaken * hTaak), hEv, hTekst);
        for (int i = 0; i < n; i++) w.addView(R.id.boven, event(c, p.events.get(i)));
        vrij -= n * hEv;
        if (n < p.events.size()) { w.addView(R.id.boven, tekst(c, "+ " + (p.events.size() - n) + " meer")); vrij -= hTekst; }
      }
    }
    int totaal = p.open.size() + p.klaar.size();
    w.addView(R.id.taken, kop(c, "Taken", totaal == 0 ? "" : p.klaar.size() + " van " + totaal + " klaar")); vrij -= hKop;
    List<Planning.Rij> rijen = new ArrayList<Planning.Rij>(p.open); rijen.addAll(p.laat);
    if (rijen.isEmpty()) { w.addView(R.id.taken, tekst(c, totaal > 0 ? "Voilà, alles is klaar." : "Nog niets gepland vandaag.")); vrij -= hTekst; }
    rijen.addAll(p.klaar);
    int n = passen(rijen.size(), vrij, hTaak, hTekst);
    for (int i = 0; i < n; i++) w.addView(R.id.taken, taak(c, rijen.get(i)));
    if (n < rijen.size()) w.addView(R.id.taken, tekst(c, "+ " + (rijen.size() - n) + " meer in Voilà"));

    if (dl) {
      w.setViewVisibility(R.id.deadline, View.VISIBLE);
      w.setTextViewText(R.id.dl_kop, (p.deadline.examen ? "Eerstvolgend examen" : "Eerstvolgende deadline") + (p.deadlinesMeer > 0 ? ", daarna nog " + p.deadlinesMeer : ""));
      w.setTextViewText(R.id.dl_titel, p.deadline.titel);
      w.setTextViewText(R.id.dl_chip, Tekst.over(p.deadlineDagen));
      int d = p.deadlineDagen;
      w.setInt(R.id.dl_chip, "setBackgroundResource", d <= 0 ? R.drawable.chip_rood : d <= 3 ? R.drawable.chip_oranje : R.drawable.chip);
      w.setTextColor(R.id.dl_chip, Color.parseColor(d <= 0 ? "#A33148" : d <= 3 ? "#8A5A28" : "#9C3B58"));
      w.setOnClickPendingIntent(R.id.deadline, voila(c, "deadlines"));
    }
    return w;
  }
  /** Hoeveel rijen passen er, met plaats voor "+ meer" als ze niet allemaal passen (altijd minstens 1). */
  static int passen(int aantal, float vrij, float rij, float meer) {
    if (aantal * rij <= vrij) return aantal;
    return Math.min(aantal, Math.max(1, (int) ((vrij - meer) / rij)));
  }
  private static RemoteViews rv(Context c, int l) { return new RemoteViews(c.getPackageName(), l); }
  private static RemoteViews tekst(Context c, String t) { RemoteViews r = rv(c, R.layout.rij_tekst); r.setTextViewText(R.id.tekst, t); return r; }
  private static RemoteViews kop(Context c, String t, String extra) { RemoteViews r = rv(c, R.layout.rij_kop); r.setTextViewText(R.id.tekst, t); r.setTextViewText(R.id.extra, extra); return r; }
  private static int kleur(String k) { try { return Color.parseColor(k); } catch (RuntimeException e) { return 0xFF8E4459; } }
  private static RemoteViews event(Context c, Planning.Rij e) {
    RemoteViews r = rv(c, R.layout.rij_event);
    r.setInt(R.id.kleur, "setColorFilter", kleur(e.kleur)); r.setTextViewText(R.id.tijd, e.tijd); r.setTextViewText(R.id.tekst, e.titel);
    if (e.examen) r.setViewVisibility(R.id.examen, View.VISIBLE);
    return r;
  }
  private static RemoteViews studie(Context c, Planning.Rij s) {
    RemoteViews r = rv(c, R.layout.rij_studie);
    r.setInt(R.id.kleur, "setColorFilter", kleur(s.kleur)); r.setTextViewText(R.id.extra, s.tijd); r.setTextViewText(R.id.tekst, s.titel);
    if (s.id != null) {
      r.setViewVisibility(R.id.vink, View.VISIBLE); r.setContentDescription(R.id.vink, "Studieblok klaar");
      r.setOnClickPendingIntent(R.id.vink, actie(c, Acties.VINK, s.id, true));
    }
    return r;
  }
  private static RemoteViews taak(Context c, Planning.Rij t) { return rij(c, t, R.layout.rij_taak); }
  private static RemoteViews rij(Context c, Planning.Rij t, int vorm) {
    RemoteViews r = rv(c, vorm);
    SpannableString s = new SpannableString(t.titel);
    if (t.belangrijk) s.setSpan(new StyleSpan(Typeface.BOLD), 0, s.length(), 0);
    if (t.klaar) s.setSpan(new StrikethroughSpan(), 0, s.length(), 0);
    r.setTextViewText(R.id.tekst, s);
    r.setTextColor(R.id.tekst, t.klaar ? 0xFF876570 : 0xFF3A1F29);
    r.setImageViewResource(R.id.vink, t.klaar ? R.drawable.vak_klaar : R.drawable.vak_leeg);
    r.setContentDescription(R.id.vink, t.klaar ? "Terug openzetten" : "Afvinken");
    r.setOnClickPendingIntent(R.id.vink, actie(c, Acties.VINK, t.id, !t.klaar, t.stap));
    if (!t.tag.isEmpty()) { r.setViewVisibility(R.id.tag, View.VISIBLE); r.setTextViewText(R.id.tag, t.tag); }
    return r;
  }
  private static PendingIntent actie(Context c, String wat, String id, boolean klaar) { return actie(c, wat, id, klaar, -1); }
  private static PendingIntent actie(Context c, String wat, String id, boolean klaar, int stap) {
    Intent i = new Intent(c, Acties.class).setAction(wat).setData(Uri.fromParts("voila", id + "/" + klaar + "/" + stap, null)).putExtra("id", id).putExtra("klaar", klaar).putExtra("stap", stap).addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
    return PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }
  /** Opent de geïnstalleerde Voilà-app als die er is, anders de browser. */
  static Intent voilaIntent(Context c, String deel) {
    Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse("https://ind-ing-bouwkunde-vr.github.io/Voila/#" + deel)).addCategory(Intent.CATEGORY_BROWSABLE).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    for (ResolveInfo r : c.getPackageManager().queryIntentActivities(i, android.content.pm.PackageManager.MATCH_ALL)) {
      String p = r.activityInfo.packageName;
      if (p.startsWith("org.chromium.webapk") || p.startsWith("com.sec.android.app.sbrowser.webapk")) { i.setPackage(p); break; }
    }
    return i;
  }
  private static PendingIntent voila(Context c, String deel) {
    return PendingIntent.getActivity(c, 0, voilaIntent(c, deel), PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
  }
  static Typeface lora(Context c) { return new Typeface.Builder(c.getAssets(), "Lora.ttf").setFontVariationSettings("'wght' 500").build(); }
  /** Een widget kan geen eigen lettertype laden, daarom wordt de datum getekend. */
  private static Bitmap titel(Context c, String t) {
    float d = c.getResources().getDisplayMetrics().density;
    Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    p.setTypeface(lora(c)); p.setColor(0xFF9C3B58); p.setTextSize(18 * d);
    Bitmap b = Bitmap.createBitmap((int) Math.ceil(p.measureText(t)) + 2, Math.round(34 * d), Bitmap.Config.ARGB_8888);
    b.setDensity(c.getResources().getDisplayMetrics().densityDpi);
    new Canvas(b).drawText(t, 0, 23 * d, p);
    return b;
  }
}
