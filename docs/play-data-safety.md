# Play Console: Veri güvenliği formu

JustRelax'ın Sahneler sürümünün dışarıya ne gönderdiğine göre hazırlandı (2026-12-17). Reklam yok. Firebase Analytics ve Crashlytics yalnızca kullanıcı ana ekrandaki kartta (ya da Ayarlar'da) izin verirse çalışır. Cevap verilene kadar ve izin yoksa hiçbir şey gönderilmez.

Google'ın tanımı: cihazdan **dışarı gönderilen** veri "toplanmış" sayılır. Yalnızca cihazda işlenen veri beyan edilmez.

## Dışarı giden veriler

| Ne | Nereye | Ne zaman |
|---|---|---|
| AI karışımı için yazılan cümle (ya da dokunulan önerinin metni); cihazdaki her sesin adı, kategorisi, türü (sürekli ya da arada bir), etiketleri ve uygulama içi kimliği, kullanıcının kendi eklediği (içe aktardığı, Freesound'dan eklediği) sesler dahil; uygulama dili. Ses dosyaları gitmez | Kendi proxy'miz (`api.mustafakoceerr.com`) üzerinden OpenAI; OpenAI bunları kendi modellerini geliştirmek için de kullanabilir | Kullanıcı AI karışımı istediğinde. Uygulama bunu göndermeden önce gösterir: Android'de yazı alanının altındaki her zaman görünen satır, iOS'ta ilk karışımdan önceki onay penceresi |
| Freesound arama metni | Proxy üzerinden Freesound | Kullanıcı arama yaptığında |
| Kurulum kimliği (rastgele, uygulamaya özel, kişiyle bağlı değil) | Proxy | AI/arama kullanılırken, istek sınırı için |
| Play Integrity belirteci | Proxy üzerinden Google | Oturum açılırken, saatte en fazla bir kez |
| Ses kataloğu ve ses indirme istekleri | CDN (`cdn.mustafakoceerr.com`) | Yalnızca iOS'ta; içerik yok, yalnızca dosya adı. Android'de sesler uygulamanın içinde gelir, indirilmez |
| Kullanım olayları (ekran adı, çalınan katalog sesinin kimliği ve kategorisi, kaydedilen karışımın ses sayısı, AI isteği ve hata türü, arama sonuç sayısı, içe aktarılan sesin türü, zamanlayıcı süresi aralığı) ve Firebase uygulama örneği kimliği; Google bunlara IP adresinden yaklaşık konum ekler | Google Firebase Analytics | Yalnızca izin verildiyse |
| Çökme raporları ve yakalanan hatalar (yığın izi, cihaz modeli, Android sürümü) | Google Firebase Crashlytics | Yalnızca izin verildiyse |

Proxy hiçbir şeyi saklamaz. İstek sınırları yalnızca 60 saniyelik sayaçlardır. Cloudflare Workers günlükleri istek yolunu (arama metni dahil) en fazla 3 gün tutar.

## Cihazdan hiç çıkmayanlar (beyan edilmez)

- **İçe aktarılan ses dosyaları:** `files/audio/user` altında kalır, hiçbir sunucuya gönderilmez. Android yedeğine de girmez; yedekleme yalnızca ayarlar dosyasını alır (`data_extraction_rules.xml`). Ses dosyası çıkmaz; bu seslerle ilgili adı, kategorisi, türü gibi bilgiler yalnızca AI karışımı istenirse gider (yukarıdaki ilk satıra bakın).
- **Kayıtlı karışımlar ve kütüphane:** cihazdaki veritabanında kalır.

## Formdaki cevaplar

**Veri toplama ve güvenlik**
- Uygulama gerekli kullanıcı veri türlerinden herhangi birini topluyor veya paylaşıyor mu? → **Evet**
- Tüm kullanıcı verileri aktarım sırasında şifreleniyor mu? → **Evet** (yalnızca HTTPS; release build düz HTTP'ye izin vermez)
- Veri silme → **Veriler 90 gün içinde otomatik olarak silinir.** Bunun doğru olması için Google Analytics'te *Yönetici → Veri saklama* süresi **2 ay** olmalı (2026-12-17'de 2 aya indirildi; 14 ayda bu cevap yanlıştır). Crashlytics 90 gün, Workers günlükleri 3 gün tutar. OpenAI'a giden metinler paylaşıldığı için OpenAI'ın kendi koşullarına tabidir.

**Veri türleri**

| Kategori → Tür | Toplanıyor | Paylaşılıyor | Geçici işleniyor | Zorunlu mu | Amaç |
|---|---|---|---|---|---|
| Uygulama etkinliği → Diğer kullanıcı tarafından oluşturulan içerik (AI cümlesi ve kullanıcının kendi eklediği seslerin adları) | Evet | **Evet**¹ | Hayır² | İsteğe bağlı | Uygulama işlevi |
| Uygulama etkinliği → Uygulama içi arama geçmişi (Freesound araması) | Evet | Hayır³ | Hayır² | İsteğe bağlı | Uygulama işlevi |
| Cihaz veya diğer kimlikler → Cihaz veya diğer kimlikler (kurulum kimliği, Play Integrity, Firebase uygulama örneği kimliği) | Evet | Hayır | Hayır | İsteğe bağlı⁴ | Dolandırıcılığı önleme, güvenlik ve uyumluluk; Analiz |
| Uygulama etkinliği → Uygulama etkileşimleri (Analytics olayları) | Evet | Hayır⁵ | Hayır | İsteğe bağlı (onay) | Analiz |
| Uygulama bilgileri ve performans → Kilitlenme günlükleri | Evet | Hayır⁵ | Hayır | İsteğe bağlı (onay) | Analiz, Uygulama işlevi |
| Uygulama bilgileri ve performans → Teşhisler | Evet | Hayır⁵ | Hayır | İsteğe bağlı (onay) | Analiz |
| Konum → Yaklaşık konum (Firebase Analytics IP adresinden şehir ve bölge çıkarır) | Evet | Hayır⁵ | Hayır | İsteğe bağlı (onay) | Analiz |

1. OpenAI hesabında "Share inputs and outputs" açık (2026-10-18, ücretsiz günlük kota için). OpenAI cümleyi ve yanıtı kendi modellerini geliştirmek için kullanabildiğinden, yalnızca bizim adımıza işleyen bir hizmet sağlayıcı sayılmaz. Bu yüzden Google'ın tanımında "paylaşım" olur. Paylaşım amacı formda yine *Uygulama işlevi*dir. Uygulama bunu göndermeden önce gösteriyor: Android'de yazı alanının altında her zaman görünen bir satır (`ai_data_notice_line`), iOS'ta ilk karışımdan önce onay penceresi. Ayar kapatılırsa bu satır "Hayır"a döner, uygulamadaki satır ve politika da değişir.
2. Proxy saklamıyor, ama OpenAI istekleri saklayabiliyor ve Workers günlükleri 3 gün kalıyor. Bu yüzden ihtiyatlı cevap "Hayır".
3. Arama, kullanıcının başlattığı ve verinin Freesound'a gideceğini beklediği bir işlem. Google bunu "paylaşım" saymaz.
4. Kurulum kimliği yalnızca AI ve Freesound kullanılınca; Firebase kimliği yalnızca Analytics onayı varsa.
5. Google Firebase bizim adımıza işleyen bir hizmet sağlayıcıdır. Google'ın tanımında bu "paylaşım" sayılmaz.

**Beyan edilmeyenler:** Ses kayıtları, fotoğraf/video, dosyalar, kesin konum, diğer performans verileri (Firebase Performance yok), kişisel bilgiler, finansal bilgiler, sağlık, mesajlar, kişiler, takvim. Reklam kimliği (AD_ID) toplanmıyor.

## Bunlar da gerekiyor

- **Gizlilik politikası** (`cdn.mustafakoceerr.com/legal/<dil>/privacy-policy.html`) şu üç noktayı söylemeli:
  - AI cümlesinin ve cihazdaki seslerin adlarının (kullanıcının kendi eklediği sesler dahil, ses dosyaları hariç) OpenAI'a gittiği ve OpenAI'ın bunları modellerini geliştirmek için kullanabildiği; aramaların Freesound'a gittiği. (2026-12-17 sürümünde politikada var.)
  - Rastgele kurulum kimliğinin yalnızca kötüye kullanımı önlemek için kullanıldığı.
  - Firebase Analytics ve Crashlytics'in yalnızca izinle çalıştığı (ana ekrandaki kart), neyi topladığı (IP adresinden yaklaşık konum dahil) ve iznin Ayarlar'dan geri alınabileceği.
  - Kullanıcının içe aktardığı ses dosyalarının cihazdan çıkmadığı (adı, kategorisi gibi bilgileri yalnızca AI karışımında gider).
- **Mikrofon:** Uygulama mikrofon kullanmıyor; `RECORD_AUDIO` izni yok.
- **Reklam kimliği:** *Uygulama içeriği → Reklam kimliği* sorusunun cevabı **Hayır**. Firebase Analytics'in eklediği `AD_ID` ve AdServices izinleri manifestten çıkarıldı (`tools:node="remove"`); `ManifestPermissionsTest` bunları geri gelirse yakalar.
- **Play Integrity:** Formdaki "Cihaz veya diğer kimlikler" satırı bunu kapsıyor. Yayından önce Google'ın güncel rehberini bir kez kontrol et: <https://developer.android.com/google/play/integrity/overview>
