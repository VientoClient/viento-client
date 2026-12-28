# Dil desteği

Durum: **yapıldı** (2026-12-29). Uygulamada 29 dil seçeneği, oyun içi HUD'da 40 dil dosyası var.

## Nasıl çalışıyor

- Kaynaklar elle yazılır: `src/i18n/en.ts` + `tr.ts` (uygulama), `client-mod/src/main/resources/assets/viento-hud/lang/en_us.json` + `tr_tr.json` (HUD).
- Öteki diller `src/i18n/langs/<kod>.json` ("sayfa/anahtar": metin) ve HUD klasöründeki `<kod>.json`. Eksik metin İngilizceye düşer.
- Dil listesi: `src/i18n/language.ts`. İlk açılışta Windows dili seçilir, Ayarlar'dan değişir. HUD, oyunun kendi dilini kullanır.
- `node tools/i18n/langs.mjs`: İngilizce aksanları (UK, Avustralya, Kanada, Yeni Zelanda) ve bölge kopyalarını (es_mx, fr_ca, de_at...) üretir,
  HUD metinlerini `client-mod-legacy`'ye kopyalar, bütün dosyaları denetler (eksik, fazla, bozuk `{x}` / `%s`).
- `node tools/i18n/langs.mjs todo`: yeni metin ekleyince hangi dilde ne eksik, listeler.

## Diller

| Grup | Diller |
|---|---|
| Elle | Türkçe, İngilizce (ABD) |
| İngilizce aksanları | UK, Avustralya, Kanada, Korsan İngilizcesi (yalnız eğlenceli kısa metinler) |
| İstenenler | İspanyolca, Fransızca, İtalyanca, Almanca, Flemenkçe, Bulgarca, Yunanca |
| Türk dilleri | Azerbaycanca, Özbekçe, Kazakça, Kırgızca, Türkmence, Tatarca |
| En çok konuşulanlar | Çince (basit), Hintçe, Arapça, Portekizce (Brezilya), Rusça, Endonezce, Japonca, Korece, Ukraynaca, Lehçe |

Minecraft'ta Türkmence yok, bu yüzden Türkmence yalnızca uygulamada var.

## Bilinen eksikler

- Çeviriler yapay zekâyla yapıldı, oyun terimleri (Overworld, Nether, etkiler) oyunun kendi dil dosyalarıyla karşılaştırıldı.
  Ana dili konuşan biri bakmadı; en az emin olunanlar Türkmence, Tatarca ve Kırgızca.
- Arapçada yazılar doğru yönde, ama sayfa düzeni soldan sağa (aynalanmadı).
- Haberler yalnızca Türkçe ve İngilizce; site ve README çevrilmedi.
