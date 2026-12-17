# Android sürümü yayınlama

Komutlar `fastlane/Fastfile`'da. Şifreler ve anahtarlar git'e girmez.

## Bir kez: anahtarlar

`local.properties` dosyasına ekle (satır sonunda boşluk bırakma):

```
RELEASE_STORE_FILE=/tam/yol/yükleme-anahtarı.jks
RELEASE_STORE_PASSWORD=
RELEASE_KEY_ALIAS=
# Yalnızca anahtar şifresi store şifresinden farklıysa:
# RELEASE_KEY_PASSWORD=
PLAY_INTEGRITY_CLOUD_PROJECT_NUMBER=
PLAY_KEY_FILE=/tam/yol/play-servis-hesabı.json
```

- **Yükleme anahtarı:** doğru dosyayı bulmak için `keytool -list -v -keystore <dosya>` çıktısındaki SHA-256'yı Play Console → *Test and release → App integrity → App signing* sayfasındaki **upload key certificate** ile karşılaştır. Aynı çıktı alias'ı da gösterir.
- **Integrity proje numarası:** Cloud Console'da `gen-lang-client-0305505013` projesinin ana sayfasındaki **Project number**. Firebase projesinin numarası değildir. Eksikse AI ve Freesound yayında çalışmaz.
- **Play anahtarı:** servis hesabının JSON dosyası. Hesabın e-postası Play Console → *Users and permissions*'ta JustRelax için sürüm ve mağaza sayfası yetkisi almış olmalı.
- **Firebase:** `androidApp/google-services.json` (Firebase konsolu, proje `justrelax-app`).

## Her sürümde

1. `androidApp/build.gradle.kts`: `versionCode` ve `versionName`.
2. `fastlane/metadata/android/<dil>/changelogs/<versionCode>.txt`: en çok 500 karakter.
3. `fastlane validate`: paketi derler, Play'e denetletir, hiçbir şeyi değiştirmez.
4. `fastlane internal`: paketi dahili teste yükler. Play'den kur, AI'ı ve Freesound'u dene; Integrity yalnızca Play'den kurulan uygulamada geçer.
5. Yasal sayfalar değiştiyse `docs/legal/README.md`, form değiştiyse `docs/play-data-safety.md`.
6. `fastlane listing`: mağaza metinlerini ve görsellerini yükler. Canlı sayfayı değiştirir.
7. `fastlane production`: aynı paketi üretime taslak olarak koyar. Yayına Play Console'dan sen gönderirsin.
