package be.voila.widget;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** Tikken in de widget: afvinken en verversen. */
public class Acties extends BroadcastReceiver {
  static final String VINK = "be.voila.widget.VINK", VERVERS = "be.voila.widget.VERVERS";
  @Override public void onReceive(Context ctx, final Intent i) {
    final Context c = ctx.getApplicationContext();
    int stap = i.getIntExtra("stap", -1);
    if (VINK.equals(i.getAction()) && stap >= 0) Winkel.stap(c, i.getStringExtra("id"), stap, i.getBooleanExtra("klaar", true));
    else if (VINK.equals(i.getAction())) Winkel.vink(c, i.getStringExtra("id"), i.getBooleanExtra("klaar", true));
    VoilaWidget.teken(c, VERVERS.equals(i.getAction()));
    final PendingResult wacht = goAsync();
    new Thread(new Runnable() { public void run() {
      final boolean[] goed = {false};
      final CountDownLatch klaar = new CountDownLatch(1);
      new Thread(new Runnable() { public void run() { try { goed[0] = Sync.nu(c); } finally { klaar.countDown(); } } }).start();
      boolean opTijd = false;
      try { opTijd = klaar.await(8, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
      if (!opTijd || !goed[0]) SyncJob.meteen(c);
      if (wacht != null) wacht.finish();
    } }).start();
  }
}
