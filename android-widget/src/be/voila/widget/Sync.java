package be.voila.widget;

import android.content.Context;
import android.util.Log;
import java.util.Iterator;
import org.json.JSONObject;

final class Sync {
  /** Stuurt afgevinkte taken door en haalt daarna de planning op. Geeft false als het opnieuw geprobeerd moet worden. */
  static synchronized boolean nu(Context c) {
    if (!Winkel.ingelogd(c)) return true;
    String uid = Winkel.p(c).getString("uid", "");
    boolean goed = false;
    try {
      JSONObject w = Winkel.wachtrij(c);
      for (Iterator<String> it = w.keys(); it.hasNext();) {
        String id = it.next(); JSONObject x = w.getJSONObject(id);
        try { Api.vink(c, uid, id, x); } catch (Api.Fout f) { if (f.code != 404 && f.code != 403) throw f; /* taak bestaat niet meer */ }
        Winkel.verstuurd(c, id, x.optLong("nr"));
      }
      Winkel.bewaar(c, Api.ophalen(c, uid), uid);
      goed = true;
    } catch (Exception e) {
      Log.w("VoilaWidget", "Synchroniseren mislukt", e);
      if (Winkel.ingelogd(c)) Winkel.p(c).edit().putBoolean("fout", true).commit();
      else goed = true;
    }
    VoilaWidget.teken(c);
    return goed;
  }
}
