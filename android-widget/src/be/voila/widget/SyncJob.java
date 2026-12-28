package be.voila.widget;

import android.app.job.JobInfo;
import android.app.job.JobParameters;
import android.app.job.JobScheduler;
import android.app.job.JobService;
import android.content.ComponentName;
import android.content.Context;
import java.time.LocalTime;

/** Elk kwartier, en meteen na een mislukte poging zodra er weer internet is. */
public class SyncJob extends JobService {
  static final int ELK_KWARTIER = 1, METEEN = 2;
  static void plan(Context c) {
    JobScheduler j = c.getSystemService(JobScheduler.class);
    if (j.getPendingJob(ELK_KWARTIER) == null)
      j.schedule(new JobInfo.Builder(ELK_KWARTIER, new ComponentName(c, SyncJob.class)).setPeriodic(15 * 60000L).setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true).build());
  }
  static void meteen(Context c) {
    c.getSystemService(JobScheduler.class).schedule(new JobInfo.Builder(METEEN, new ComponentName(c, SyncJob.class))
        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setBackoffCriteria(30000L, JobInfo.BACKOFF_POLICY_EXPONENTIAL).setPersisted(true).build());
  }
  static void stop(Context c) { c.getSystemService(JobScheduler.class).cancelAll(); }

  @Override public boolean onStartJob(final JobParameters p) {
    if (p.getJobId() == ELK_KWARTIER && LocalTime.now().getHour() < 6) { VoilaWidget.teken(this); return false; }
    new Thread(new Runnable() { public void run() {
      boolean goed = Sync.nu(getApplicationContext());
      jobFinished(p, !goed && p.getJobId() == METEEN);
    } }).start();
    return true;
  }
  @Override public boolean onStopJob(JobParameters p) { return p.getJobId() == METEEN; }
}
