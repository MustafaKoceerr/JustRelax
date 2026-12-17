# Senin yapacakların

Claude'un tek başına yapamadığı işler, yalnızca hâlâ açık olanlar. Bir iş bitince satırı sil. Şifre, anahtar ya da e-posta yazma.

## 1. Yeni sürümden önce (Sahneler)
- [ ] **Sesleri ve sahneleri dinle.** Claude sesi duyamaz, yalnızca ölçer; kaliteyi sen belirlersin. 51 ses ve 19 sahne `tools/sound-pipeline/dist/v2/review.html` sayfasında (yoksa `tools/sound-pipeline/README.md`'deki komutla üretilir). Beğenmediğin sesi ya da sahneyi söyle, değiştirelim; sahnelerin ses düzeyleri de dinledikten sonra son hâlini alır. Baykuş, sis düdüğü, saat tik-takı ve plak çıtırtısı yeni CC0 kayıtlar: sayfa adreslerini ve lisanslarını `tools/sound-pipeline/manifest.json`'da bir kez gözden geçir.
- [ ] **OpenAI "Share inputs and outputs" ayarını kapatıp kapatmayacağına karar ver.** Şu an açık (ücretsiz günlük kota için). Kapatırsan günlük kota gider, aylık 5 $ sınır durur ve üç şey değişir: uygulamadaki satır ("modellerini geliştirmek için kullanılabilir" kısmı silinir), gizlilik politikası ve veri güvenliği formundaki AI satırı ("Paylaşılıyor"). Açık bırakırsan hiçbir şey değişmez. Neden önemli: Android'de onay penceresi kalktı, bu yüzden politikadaki "rıza" dayanağı (GDPR/KVKK) zayıf kalabilir; ayarı kapatıp dayanağı "hizmetin sunulması" yapmak daha güvenli görünüyor. Bu hukuki görüş değildir; gerekirse bir uzmana sor.
- [ ] **Çevirileri anadili konuşan birine baktır.** Hindi, Japonca ve Korece başta olmak üzere 12 dilin hepsi (uygulama metinleri ve `docs/legal`) anadili konuşan biri tarafından kontrol edilmedi; hukuki metinler için bu daha önemli.
- [ ] Sürüm numarasına ve yayına karar ver. Numara, etiket ve Play'e çıkış ayrıca sorulur.

## 2. Play Integrity
- [ ] Cloud Console'da `gen-lang-client-0305505013` projesinde *APIs & Services → Enabled APIs* altında **Google Play Integrity API**'nin açık olduğunu bir kez kontrol et.

## 3. OpenAI
- [ ] Eski v1 anahtarının hesabı bulunamadı. Bulursan (Gmail'de `from:openai.com`, myaccount.google.com/connections) o anahtarı **Revoke** et.

## 4. Yayın
- [ ] **İmzalı AAB'yi komutla al.** Şifreleri sen yaz; `local.properties` git'e girmez:
  ```
  RELEASE_STORE_FILE=/jks/dosyasının/tam/yolu.jks
  RELEASE_STORE_PASSWORD=
  RELEASE_KEY_ALIAS=upload
  # Anahtar şifresi store şifresinden farklıysa:
  # RELEASE_KEY_PASSWORD=
  ```
  Sonra `./gradlew :androidApp:bundleRelease` çalıştır. Çıktı: `androidApp/build/outputs/bundle/release/androidApp-release.aab`. Bu satırlar yoksa release imzasız çıkar; Android Studio'daki *Generate Signed App Bundle* sihirbazı da çalışmaya devam eder.
  İmzayı kontrol et: `keytool -printcert -jarfile androidApp/build/outputs/bundle/release/androidApp-release.aab` çıktısındaki SHA-256, Play Console → *Uygulama bütünlüğü → Play Uygulama İmzalama* sayfasındaki **yükleme anahtarı sertifikasının** SHA-256'sıyla aynı olmalı.
- [ ] Internal testing kanalına imzalı AAB'yi yükle. Sürüm notunu `fastlane/metadata/android/en-US/changelogs/` altındaki yeni sürümün dosyasından yapıştır. Play'den kurulan sürümde AI karışımını ve Freesound aramasını dene; Integrity yalnızca Play'den kurulan uygulamada geçer. İnternet kapalıyken de bir sahneye dokunup çaldığını gör.
- [ ] Sorun yoksa aynı sürümü **Production**'a terfi ettir (*Promote release*). Önce aşağıdaki 5. ve 6. bölüm tamam olmalı.

## 5. Yasal sayfalar ve veri güvenliği (yeni sürümle birlikte)
- [ ] **Yasal sayfaları yayınla.** Gizlilik politikası ve kullanım koşulları değişti (kaldırılan destek ekranının paragrafları çıktı; AI'a giden verinin ses adlarını da içerdiği, bildirimin göndermeden önce gösterildiği, analiz iznini ana ekrandaki kartın sorduğu yazıldı; tarih 2026-12-17). Yayınlama komutu `docs/legal/README.md`'de; sonra Cloudflare önbelleğini temizle. Sürümden önce yayınla, çünkü uygulamadaki bağlantı bu sayfalara gidiyor.
- [ ] **Veri güvenliği formunu güncelle** (`docs/play-data-safety.md`'ye göre). AI satırı: **Paylaşılıyor: Evet**, içerik artık kullanıcının eklediği seslerin adlarını da kapsıyor (ses dosyaları gitmez).
- [ ] *Uygulama içeriği → Reklam kimliği* sorusuna **Hayır** de. Manifestte `AD_ID` izni yok; eski bir beyanda "Evet" varsa düzelt.

- [ ] **iOS yayınından önce politikayı tamamla:** Apple App Attest (iOS'ta Play Integrity'nin karşılığı), iOS'ta Firebase kullanımı ve iOS'ta analiz izninin farklı sorulması (açılış/onay penceresi akışı) politikada yok; ekle ve 12 dilde yayınla.

## 6. Play mağaza sayfası
Görseller `fastlane/metadata/android/en-US/images/` altında; nasıl üretildikleri `tools/store-assets/README.md`'de.
- [ ] **Görselleri yenile.** Mevcut ekran görüntüleri eski 5 sekmeli uygulamayı (Mixer, Discover, Saved) gösteriyor. Yeni 3 sekmeli uygulamaya göre yeniden üretilmeli; Claude üretir, sen onaylarsın. Sonra Play Console → *Grow users → Store presence → Main store listing → Graphics* (İngilizce) altına yükle: ikon, feature graphic, telefon (8), 7 inç tablet (8), 10 inç tablet (8).
- [ ] Uygulama adı Play'de nasıl yazılıyor? Görsellerde ve uygulamada "JustRelax"; bildirim ve açılış ekranında "Just Relax". Hangisini istediğini söyle, hepsini ona çeviririm.

## 7. Firebase
- [ ] Yeni bir bilgisayarda ya da CI'da Firebase'li build gerekirse `google-services.json`'u konsoldan indir (*Project settings → Your apps*; proje `justrelax-app`). iOS için `GoogleService-Info.plist` de aynı yerden. İkisi de git'e girmez.

## 8. Performans
Telefonda yapılan ölçümler `docs/perf/results.md`'de. Benchmark sürümü ayrı paket adıyla (`com.mustafakoceerr.justrelax.benchmark`) kurulur ve Play sürümüyle yan yana durabilir.
- [ ] Telefonundaki JustRelax'ı Play Store'dan yeniden kur (ilk denemede ana kullanıcıdan kaldırıldı).
- [ ] Ses kaydırıcısı düzeltmelerini telefonda ölç. Telefonu USB ile bağla, *Stay awake* açık olsun, uygulamayı bir kez aç, sonra bana "ölç" de. Benchmark adımları yeni ekranlara uyarlandı ama cihazda hiç koşmadı; ilk koşuda bozuk bir adım çıkabilir. Komut: `ANDROID_SERIAL=R68R800REKZ ./gradlew :benchmark:connectedBenchmarkReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.mustafakoceerr.justrelax.benchmark.LibraryBenchmark#dragVolume`. Sonucu `docs/perf/results.md`'ye yazarım.
- [ ] İsteğe bağlı: telefon bağlıyken bana "profil" de; Baseline Profile'ı yeniden üretirim (ekranlar değişti, eskisi artık tam uymuyor).
- [ ] İstersen benchmark uygulamalarını kaldır: `adb uninstall com.mustafakoceerr.justrelax.benchmark` ve `adb uninstall com.mustafakoceerr.justrelax.macrobenchmark`.

## 9. iOS sesi
Simülatör kilit ekranında uygulamaların sesini göstermiyor ve uygulamalar arasında hakemlik yapmıyor (Safari ile JustRelax aynı anda çalabiliyor). Bu yüzden şunlar ilk TestFlight sürümünde bir iPhone'da (iOS 27+) denenmeli:
- [ ] Kilit ekranında ve Denetim Merkezi'nde JustRelax görünüyor: "Rahatlatıcı Sesler" başlığı, yaprak görseli, oynat/duraklat çalışıyor.
- [ ] Başka bir uygulama (Müzik, YouTube) çalmaya başlayınca JustRelax susuyor ve kendiliğinden devam etmiyor.
- [ ] Arama gelince ses duruyor, kapanınca devam ediyor; kulaklığı çıkarınca duruyor.
- [ ] Uygulamayı açık bırakıp kilitle, 10 dakika bekle: ses sürüyor.
- [ ] Döngünün başa dönüşünde boşluk ya da tık var mı (yerleşik bir ses ve içe aktarılmış uzun bir ses)?
- [ ] **Kaldığı yerden devam iOS'ta da çalışıyor.** Son sahneyi saklayan ve açılışta geri yükleyen kod ortak; iOS ekranlarına dokunulmadı ama iOS da açılışta son sahneyi duraklatılmış getirir. iOS işinde dene: bir sahne çal, uygulamayı kapat, yeniden aç; oynatıcıda duraklatılmış bekliyor ve tek dokunuşla devam ediyor mu, kilit ekranında henüz çalınmamışken ne görünüyor?

## 10. iOS yayını
Xcode projesi hazır (bundle id `com.mustafakoceerr.justrelax`, sürüm 3.0.0) ve arayüz SwiftUI ile yazıldı. iOS henüz yayında değil; iOS hâlâ eski 5 sesi CDN'den indirir, Android'deki gibi 51 sesi uygulamayla getirmez. Bu işi iOS'a geçerken ayrıca ele alırız.
- [ ] Xcode → *Settings → Accounts*'ta Apple ID'nle giriş yap. Team ID'yi (developer.apple.com → *Membership*) bana söyle ya da `iosApp/Configuration/Config.xcconfig`'teki `TEAM_ID=` satırına yaz (şu an boş). Sunucunun App Attest kontrolü de bunu bekliyor.
- [ ] Team ID belli olunca `server/api-proxy/wrangler.jsonc`'deki `APPLE_APP_ID`'yi (şu an boş) `<Team ID>.com.mustafakoceerr.justrelax` yap ve `npm run deploy` ile Worker'ı yayınla (ya da bana söyle, ben yaparım). Boşken iOS'ta AI ve Freesound "doğrulanamadı" der.
- [ ] App Store Connect'te *My Apps → +* ile `com.mustafakoceerr.justrelax` bundle id'li uygulamayı aç. App ID'de **App Attest** yeteneği açık olmalı; Xcode otomatik imzalamada kendisi açar.
- [ ] İlk TestFlight sürümünde AI karışımını ve Freesound aramasını dene. App Attest yalnızca gerçek iPhone'da çalışır; sunucu tarafı gerçek Apple verileriyle test edildi ama cihazda hiç denenmedi.
- [ ] App Store Connect → *App Privacy* anketini `iosApp/iosApp/PrivacyInfo.xcprivacy`'deki listeye göre doldur: kullanıcı içeriği (AI cümlesi ve ses adları), arama geçmişi, cihaz kimliği, ürün etkileşimi ve çökme verisi; hiçbiri kimliğe bağlı değil, takip yok.
- [ ] Crashlytics iOS'ta henüz gerçek bir çökmeyle denenmedi; ilk TestFlight sürümünde Ayarlar'da izin verip konsolda raporların geldiğine bak.

## 11. İsteğe bağlı
- [ ] GitHub → *Settings → General → Automatically delete head branches*'i aç; birleşen PR dalları kendiliğinden silinir.
