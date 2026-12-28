package be.voila.widget;

import android.app.Activity;
import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

public class LoginActivity extends Activity {
  private EditText mail, wacht;
  private TextView fout, uitleg;
  private Button hoofd, tweede;
  private boolean bezig;

  @Override protected void onCreate(Bundle b) {
    super.onCreate(b);
    setContentView(R.layout.login);
    mail = findViewById(R.id.mail); wacht = findViewById(R.id.wacht); fout = findViewById(R.id.fout); uitleg = findViewById(R.id.uitleg);
    hoofd = findViewById(R.id.hoofd); tweede = findViewById(R.id.tweede);
    ((TextView) findViewById(R.id.titel)).setTypeface(VoilaWidget.lora(this));
    hoofd.setOnClickListener(new View.OnClickListener() { public void onClick(View v) { if (Winkel.ingelogd(LoginActivity.this)) plaats(); else login(); } });
    tweede.setOnClickListener(new View.OnClickListener() { public void onClick(View v) {
      Winkel.uitloggen(LoginActivity.this); SyncJob.stop(LoginActivity.this); VoilaWidget.teken(LoginActivity.this); toon(); } });
    wacht.setOnEditorActionListener(new TextView.OnEditorActionListener() { public boolean onEditorAction(TextView v, int a, KeyEvent e) { login(); return true; } });
    toon();
  }
  private void toon() {
    boolean in = Winkel.ingelogd(this);
    findViewById(R.id.form).setVisibility(in ? View.GONE : View.VISIBLE);
    tweede.setVisibility(in ? View.VISIBLE : View.GONE);
    fout.setText("");
    hoofd.setText(in ? "Widget op het startscherm zetten" : "Inloggen");
    uitleg.setText(in ? "Je bent ingelogd als " + Winkel.p(this).getString("mail", "") + ". Zet de widget op je startscherm en sleep hem naar het vak Vandaag."
        : "Log één keer in met het e-mailadres en wachtwoord van Voilà. Je wachtwoord wordt niet bewaard.");
  }
  private void plaats() {
    AppWidgetManager m = getSystemService(AppWidgetManager.class);
    if (!m.isRequestPinAppWidgetSupported() || !m.requestPinAppWidget(new ComponentName(this, VoilaWidget.class), null, null))
      fout.setText("Houd een lege plek op je startscherm ingedrukt, kies Widgets en zoek Voilà widget.");
  }
  private void login() {
    if (bezig) return;
    final String m = mail.getText().toString().trim(), w = wacht.getText().toString();
    if (m.isEmpty() || w.isEmpty()) { fout.setText("Vul je e-mailadres en wachtwoord in."); return; }
    bezig = true; hoofd.setText("Even geduld…"); fout.setText("");
    ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(wacht.getWindowToken(), 0);
    final Context c = getApplicationContext();
    new Thread(new Runnable() { public void run() {
      String f = "";
      try { Api.inloggen(c, m, w); } catch (Api.Fout e) {
        f = e.naam.matches("(INVALID_LOGIN|INVALID_PASSWORD|EMAIL_NOT_FOUND|INVALID_EMAIL).*") ? "E-mailadres of wachtwoord is fout."
            : e.naam.startsWith("TOO_MANY") ? "Te veel pogingen. Wacht even en probeer opnieuw." : "Inloggen lukte niet (" + e.naam + ").";
      } catch (Exception e) { f = "Geen verbinding. Controleer je internet."; }
      final String melding = f;
      runOnUiThread(new Runnable() { public void run() { bezig = false; if (melding.isEmpty()) wacht.setText(""); toon(); fout.setText(melding); } });
      if (melding.isEmpty()) { SyncJob.plan(c); VoilaWidget.teken(c); if (!Sync.nu(c)) SyncJob.meteen(c); }
    } }).start();
  }
}
