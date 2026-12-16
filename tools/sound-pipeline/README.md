# Ses pipeline'ı

`pipeline.py`, `manifest.json`'dan uygulamanın ses paketini üretir: `sounds-v2.json` ve `audio/*.ogg` (Opus, 48 kHz, mono). Her klibi ölçer, sonucu `report.md`'ye yazar ve dinlemek için `review.html` çıkarır.

- **Android** paketi APK'dan okur: `androidApp/src/main/assets/sounds/`. Debug ve release aynı paketi kullanır (`AssetSoundCatalog`). İlk dokunuş internetsiz çalar. Yeni ya da değişen ses uygulama güncellemesiyle gelir.
- **iOS** hâlâ CDN'deki eski kataloğu (`<CDN>/v2/sounds-v2.json`) okur. Bu manifest'teki 51 sesin hepsi `is_initial: true`, çünkü Android kurulumu yalnızca bunları hazırlıyor. Bu paket CDN'e yüklenirse iOS da ilk açılışta 51 sesin hepsini (yaklaşık 10 MB) indirir. Yüklemeden önce bunu göze al.

Gerekenler: `python3`, `curl`, libopus'lu `ffmpeg`/`ffprobe`. Başka bir Python paketi gerekmez.

## Komutlar

```sh
# Testler (saf fonksiyonlar)
python3 -m unittest discover -s tools/sound-pipeline

# Paketi üret: ölçümden geçmeyen klip varsa paket klasörüne dokunmaz ve hata verir
python3 tools/sound-pipeline/pipeline.py tools/sound-pipeline/manifest.json androidApp/src/main/assets/sounds

# Her zemin için kaynaktaki en iyi döngü başlangıcını ve uzunluğunu öner
python3 tools/sound-pipeline/pipeline.py tools/sound-pipeline/manifest.json --suggest-loops
```

Rapor ve dinleme sayfası `tools/sound-pipeline/dist/v2/` altına yazılır (`--report-dir` ile değişir; `dist/` git'te yok sayılır). Paketi yeniden ürettikten sonra sözleşme testini çalıştır:
`./gradlew :core:data:testAndroidHostTest --tests '*PipelineCatalogContractTest'`. Bu test her hazır sahnenin seslerinin pakette olduğunu ve türlerinin uyduğunu da sınar. Paket klasörü test görevinin girdisi olduğu için paket değişince test kendiliğinden yeniden koşar; `--rerun` gerekmez.

## Nasıl işliyor

- **Zemin (BED):** tek döngü. Kaynağın `start`'ından başlar, `length` saniye sürer. Sonu `crossfade` saniyelik çapraz geçişle başına bağlanır. `crossfade: 0`, zaten döngü olan kaynağı olduğu gibi alır (lo-fi, saat, plak cızırtısı).
- **Olay (EVENT):** kısa klipler. Elle (`clips`) ya da ses seviyesine göre otomatik (`detect`) kesilir.
- **Ses seviyesi:** her dosyaya tek kazanç uygulanır. Zemin −24 LUFS, olay −20 LUFS, tepe en çok −1 dBTP (`peak_ceiling_db` ile düşürülebilir). Kazanç sabit olduğu için döngü dikişi bozulmaz. Her kaynaktan 20 Hz altı süzülür; duyulmaz, ama Opus'un DC süzgeci döngünün iki ucunu farklı büker.
- **Opus'ta dikişsiz döngü:** Opus, akışın ilk ve son milisaniyelerini bozar. Döngü dönüp başa geldiğinde bu tık olarak duyulur. Bu yüzden zemin, başında kendi son 80 ms'iyle ve sonunda kendi ilk karesiyle birlikte kodlanır. Akış bu fazlalıkları atlar: başta pre-skip, sonda son paket silinir. Döngü ayrıca tam sayıda 20 ms kareye denk gelecek kadar esnetilir (en çok %0,2, perdede birkaç sent). ExoPlayer Ogg Opus'un sonunu kırpmadığı için son karedeki dolgu her turda kısa bir boşluk olarak çalardı.

## Ölçüm

Her klip, uygulamanın çözeceği hâliyle ölçülür. Sınırlar `pipeline.py`'de (`BED_LIMITS`, `EVENT_LIMITS`). Her sınır, ölçümün en çok alabileceği değerdir:

| Ölçüm | Ne |
|---|---|
| `true_peak_db`, `lufs_shortfall_db` | Tepe ve hedef ses seviyesinin ne kadar altında kalındığı |
| `seam_level_db` | Çapraz geçişten hemen önceki ve hemen sonraki yarım saniyenin seviye farkı |
| `seam_jump` | Dikişteki örnek sıçraması / sesin kendi %99,9'luk adımı (tık) |
| `seam_step_db` | Dikişteki en büyük 100 ms seviye adımının döngünün geri kalanına göre fazlası |
| `burst_db`, `dropout_db` | En gür 400 ms'in ortancaya göre fazlası (patlama, ses, geçen araba); en sessiz %2'nin eksiği (boşluk) |
| `end_padding_ms` | ExoPlayer'ın döngüden sonra çalacağı fazlalık. Hep 0 olmalı |
| `rhythm_seam_pct` | `rhythmic` seslerde dikişten geçen vuruş aralığının olağan aralıktan farkı |
| `lead_silence_s`, `floor_below_peak_db` | Olay klibinin ne kadar geç başladığı; arka planının en gür anın ne kadar altında kaldığı |
| `floor_db` | Taban seviyesi (yalnızca rapor için) |

Bir sesin doğası bir sınırı aşmayı gerektiriyorsa (dalga kabarır, müzikte es olur) o sesin `limits` alanında gevşetilir ve nedeni `note`'a yazılır.

## Manifest

```json
{"sounds": [
  {"id": "rain_light", "source": "v1:rain_light", "category": "RAIN", "kind": "BED", "license": "OWN",
   "tags": ["rain"], "is_initial": true, "bed": {"start": 19.5, "length": 30, "crossfade": 3}},
  {"id": "owl", "source": "raw/owl.ogg", "names": {"en": "Owl", "tr": "Baykuş"}, "category": "NATURE",
   "icon": "NIGHT", "kind": "EVENT", "default_frequency": "RARE", "license": "CC0",
   "attribution": {"title": "OwlAndTheHarvestMoon.wav", "author": "Sclolex", "url": "https://freesound.org/people/Sclolex/sounds/363472/"},
   "filter": "highpass=f=120,lowpass=f=1200", "clips": [{"start": 1.15, "length": 3.0}]}
]}
```

- `source`:
  - `v1:<id>` eski CDN'deki mp3'ü indirir (`.cache/`). Adlar v1 kataloğundan 12 dilde gelir; `names` alanı bunları ezer.
  - Başka bir değer, manifest'e göre göreli bir dosya yoludur. Bu durumda `names.en` zorunlu.
- **Olay klipleri:** `clips: [{"start", "length"}]` ya da `detect: {"count", "min_length", "max_length"}`. `detect`, taban seviyesinin 10 dB üstüne çıkan bir tepe arar ve bölgeyi ses tabanın 4 dB üstünde kaldıkça uzatır. Hiç klip çıkmazsa pipeline hata verir; o zaman `clips` ile elle yaz.
- **İsteğe bağlı:** `filter` (kaynağa uygulanan ffmpeg süzgeci; çatırtıyı yumuşatan `alimiter` gibi), `peak_ceiling_db`, `rhythmic` (vuruş aralığı ölçülür), `limits`, `note`.
- **Geçerli değerler:** `category`, `icon`, `kind`, `default_frequency` ve `license` adları `core:model` enum'larıyla aynı olmalı.
- **Lisans:** CC-BY `attribution` ister. CC0 seslerde de başlık, yazar ve sayfa adresi `attribution`'a yazılır. `license_note` yalnızca hatırlatmadır, kataloğa yazılmaz. v1 seslerinin kullanım hakkını sahibi 2026-12-17'de onayladı (`OWN`).
- **`raw/`:** CC0 kaynaklar. Freesound'da orijinal dosya giriş istediği için sayfanın herkese açık yüksek kaliteli önizlemesi kullanıldı. `owl.ogg` önizlemedeki dört baykuş çağrısının kesitidir (mono, Opus 128k); diğerleri önizlemenin kendisidir.

## Dinleme

`dist/v2/review.html` tek dosyadır, sesler içine gömülüdür. Çift tıklayınca açılır; Chrome ya da Firefox kullan (Safari Ogg Opus'u çözemeyebilir).

- Üstte 19 hazır sahne bulunur. Karışım `PresetScenes.kt`'deki düzeylerle çalar; arada bir gelen sesler uygulamadaki sıklık aralıklarıyla gelir.
- Altta 51 tekil ses bulunur. "Dikişi dinle" döngünün eklendiği yeri yaklaşık 3 saniye sonra çalar.

Her satırda "beğendim / beğenmedim" ve not alanı vardır. "Notları kopyala" düğmesi bunları tek metin olarak kopyalar.

## CDN (yalnızca iOS)

Android CDN'i okumaz. iOS'a yeni paketi vermek için `androidApp/src/main/assets/sounds/` içeriğini Cloudflare R2'deki `justrelax-assets` bucket'ına, `v2/` altına yükle (Wrangler girişli olmalı). Önce yukarıdaki `is_initial` uyarısını oku.

```sh
cd androidApp/src/main/assets/sounds
for f in audio/*.ogg; do
  npx wrangler r2 object put "justrelax-assets/v2/$f" --file "$f" \
    --content-type audio/ogg --cache-control "public, max-age=86400" --remote
done
npx wrangler r2 object put justrelax-assets/v2/sounds-v2.json --file sounds-v2.json \
  --content-type "application/json; charset=utf-8" --cache-control "public, max-age=300" --remote
```

`cdn.mustafakoceerr.com` önbellekli bir kuralla sunulur: klipler 1 gün, katalog 5 dakika önbellekte kalır. Var olan bir dosyanın üzerine yazdıysan Cloudflare panelinden (Caching → Purge Cache → Custom Purge) o URL'leri temizle. Temizleme ücretsizdir. R2'nin ücretsiz kotası bu paket için fazlasıyla yeter.
