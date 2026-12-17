# Senin yapacakların

Claude'un tek başına yapamadığı işler, yalnızca hâlâ açık olanlar. Bir iş bitince satırı sil. Şifre, anahtar ya da e-posta yazma.

## 1. 4.0.0 için, sırayla
- [ ] **OpenAI paylaşımını kontrol et.** platform.openai.com → *Settings → Organization → Data controls → Sharing*: "Share inputs and outputs with OpenAI" **açık** kalsın (ücretsiz günlük kota için), mümkünse yalnızca JustRelax'ın projesinde. Sayfada "You're eligible for free daily usage" yazmalı ve hesapta artı bakiye olmalı. Uygulamadaki satır, gizlilik politikası ve veri güvenliği cevapları açık olduğunu varsayar.
- [ ] **Anahtarları gir.** `docs/RELEASING.md`'deki `local.properties` satırları: yükleme anahtarı, Integrity proje numarası, Play servis hesabı dosyası.
- [ ] Cloud Console'da `gen-lang-client-0305505013` projesinde **Google Play Integrity API**'nin açık olduğunu kontrol et.
- [ ] **Mağaza görsellerini ve metinlerini onayla.** `fastlane/metadata/android/` altında. Eski açıklama uygulamada olmayan şeyler vaat ediyordu (rehberli meditasyon, nefes egzersizi, özel frekanslar); yenisi yalnızca var olanları anlatır.
- [ ] **Adı seç:** "JustRelax" mı "Just Relax" mı? Mağazada "Just Relax", uygulama simgesinin altında ve feature graphic'te "JustRelax" yazıyor.
- [ ] **Dahili testte dene** (`fastlane internal` sonrası): AI karışımı, Freesound araması, internet kapalıyken bir sahne.
- [ ] **Yasal sayfaları yayınla** (`docs/legal/README.md`) ve Cloudflare önbelleğini temizle. Üretimden önce.
- [ ] **Veri güvenliği formunu doldur** (`docs/play-data-safety.md`). Mağazada şu an "veri toplanmıyor" yazıyor, bu yanlış.
- [ ] *App content → Advertising ID* sorusuna **Hayır** de.
- [ ] Play Console'dan üretim taslağını gönder.
- [ ] **Çevirileri anadili konuşan birine baktır.** 12 dilin hepsi, özellikle Hintçe, Japonca, Korece ve `docs/legal`.

## 2. iOS politikası
- [ ] **iOS yayınından önce politikayı tamamla:** Apple App Attest (iOS'ta Play Integrity'nin karşılığı), iOS'ta Firebase kullanımı ve iOS'ta analiz izninin farklı sorulması (açılış/onay penceresi akışı) politikada yok; ekle ve 12 dilde yayınla.

## 3. OpenAI
- [ ] Eski v1 anahtarının hesabı bulunamadı. Bulursan (Gmail'de `from:openai.com`, myaccount.google.com/connections) o anahtarı **Revoke** et.

## 4. Firebase
- [ ] Yeni bir bilgisayarda ya da CI'da Firebase'li build gerekirse `google-services.json`'u konsoldan indir (*Project settings → Your apps*; proje `justrelax-app`). iOS için `GoogleService-Info.plist` de aynı yerden. İkisi de git'e girmez.

## 5. Performans
Telefonda yapılan ölçümler `docs/perf/results.md`'de. Benchmark sürümü ayrı paket adıyla (`com.mustafakoceerr.justrelax.benchmark`) kurulur ve Play sürümüyle yan yana durabilir.
- [ ] Telefonundaki JustRelax'ı Play Store'dan yeniden kur (ilk denemede ana kullanıcıdan kaldırıldı).
- [ ] Ses kaydırıcısı düzeltmelerini telefonda ölç. Telefonu USB ile bağla, *Stay awake* açık olsun, uygulamayı bir kez aç, sonra bana "ölç" de. Benchmark adımları yeni ekranlara uyarlandı ama cihazda hiç koşmadı; ilk koşuda bozuk bir adım çıkabilir. Komut: `ANDROID_SERIAL=R68R800REKZ ./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mustafakoceerr.justrelax.benchmark.LibraryBenchmark#dragVolume`. Sonucu `docs/perf/results.md`'ye yazarım.
- [ ] İsteğe bağlı: telefon bağlıyken bana "profil" de; Baseline Profile'ı yeniden üretirim (ekranlar değişti, eskisi artık tam uymuyor).
- [ ] İstersen benchmark uygulamalarını kaldır: `adb uninstall com.mustafakoceerr.justrelax.benchmark` ve `adb uninstall com.mustafakoceerr.justrelax.macrobenchmark`.

## 6. iOS sesi
Simülatör kilit ekranında uygulamaların sesini göstermiyor ve uygulamalar arasında hakemlik yapmıyor (Safari ile JustRelax aynı anda çalabiliyor). Bu yüzden şunlar ilk TestFlight sürümünde bir iPhone'da (iOS 27+) denenmeli:
- [ ] Kilit ekranında ve Denetim Merkezi'nde JustRelax görünüyor: "Rahatlatıcı Sesler" başlığı, yaprak görseli, oynat/duraklat çalışıyor.
- [ ] Başka bir uygulama (Müzik, YouTube) çalmaya başlayınca JustRelax susuyor ve kendiliğinden devam etmiyor.
- [ ] Arama gelince ses duruyor, kapanınca devam ediyor; kulaklığı çıkarınca duruyor.
- [ ] Uygulamayı açık bırakıp kilitle, 10 dakika bekle: ses sürüyor.
- [ ] Döngünün başa dönüşünde boşluk ya da tık var mı (yerleşik bir ses ve içe aktarılmış uzun bir ses)?
- [ ] **Kaldığı yerden devam iOS'ta da çalışıyor.** Son sahneyi saklayan ve açılışta geri yükleyen kod ortak; iOS ekranlarına dokunulmadı ama iOS da açılışta son sahneyi duraklatılmış getirir. iOS işinde dene: bir sahne çal, uygulamayı kapat, yeniden aç; oynatıcıda duraklatılmış bekliyor ve tek dokunuşla devam ediyor mu, kilit ekranında henüz çalınmamışken ne görünüyor?

## 7. iOS yayını
Xcode projesi hazır (bundle id `com.mustafakoceerr.justrelax`, sürüm 4.0.0) ve arayüz SwiftUI ile yazıldı. iOS henüz yayında değil; iOS hâlâ eski 5 sesi CDN'den indirir, Android'deki gibi 51 sesi uygulamayla getirmez. Bu işi iOS'a geçerken ayrıca ele alırız.
- [ ] Xcode → *Settings → Accounts*'ta Apple ID'nle giriş yap. Team ID'yi (developer.apple.com → *Membership*) bana söyle ya da `iosApp/Configuration/Config.xcconfig`'teki `TEAM_ID=` satırına yaz (şu an boş). Sunucunun App Attest kontrolü de bunu bekliyor.
- [ ] Team ID belli olunca `server/api-proxy/wrangler.jsonc`'deki `APPLE_APP_ID`'yi (şu an boş) `<Team ID>.com.mustafakoceerr.justrelax` yap ve `npm run deploy` ile Worker'ı yayınla (ya da bana söyle, ben yaparım). Boşken iOS'ta AI ve Freesound "doğrulanamadı" der.
- [ ] App Store Connect'te *My Apps → +* ile `com.mustafakoceerr.justrelax` bundle id'li uygulamayı aç. App ID'de **App Attest** yeteneği açık olmalı; Xcode otomatik imzalamada kendisi açar.
- [ ] İlk TestFlight sürümünde AI karışımını ve Freesound aramasını dene. App Attest yalnızca gerçek iPhone'da çalışır; sunucu tarafı gerçek Apple verileriyle test edildi ama cihazda hiç denenmedi.
- [ ] App Store Connect → *App Privacy* anketini `iosApp/iosApp/PrivacyInfo.xcprivacy`'deki listeye göre doldur: kullanıcı içeriği (AI cümlesi ve ses adları), arama geçmişi, cihaz kimliği, ürün etkileşimi ve çökme verisi; hiçbiri kimliğe bağlı değil, takip yok.
- [ ] Crashlytics iOS'ta henüz gerçek bir çökmeyle denenmedi; ilk TestFlight sürümünde Ayarlar'da izin verip konsolda raporların geldiğine bak.

## 8. İsteğe bağlı
- [ ] GitHub → *Settings → General → Automatically delete head branches*'i aç; birleşen PR dalları kendiliğinden silinir.
