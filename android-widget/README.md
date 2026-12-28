# Voilà widget voor Android

Kleine Android-app met een widget voor het startscherm: datum, studieblok met deeltaken, agenda, taken van vandaag (afvinken kan in de widget) en de eerstvolgende deadline of het eerstvolgende examen. Ze leest en schrijft rechtstreeks in hetzelfde Firebase-project als Voilà, met dezelfde beveiligingsregels.

**Installeren:** open op de tablet `https://ind-ing-bouwkunde-vr.github.io/Voila/android-widget/voila-widget.apk` (Android 12 of nieuwer).

- `src/`: `Planning` bepaalt wat er vandaag te zien is (zelfde regels als `widget.html`, pas ze samen aan), `Api` praat met Firebase, `Winkel` bewaart alles op de tablet, `VoilaWidget` tekent, `Acties` verwerkt tikken, `SyncJob` ververst elk kwartier.
- `build.sh`: bouwt de APK. Verhoog eerst `versionCode` in `AndroidManifest.xml`.
- `test/`: Robolectric-tests tegen de Firestore-emulator met `../firestore.rules`.
- De sleutel waarmee de app ondertekend is, staat niet op GitHub. Zonder die sleutel kan een nieuwe versie niet over de oude geïnstalleerd worden.
- Het wachtwoord wordt niet bewaard, enkel een aanmeldtoken in de afgeschermde opslag van de app.
