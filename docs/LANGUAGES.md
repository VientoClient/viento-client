# Dil desteği planı (kullanıcı isteği, 2026-12-28)

Durum: **yapılmadı**, HUD 0.4 işi bittikten sonra ayrı iş olarak ele alınacak.

## Diller

| Dil | Uygulama kodu | Oyun içi HUD dosyası | Durum |
|---|---|---|---|
| Türkçe | `tr` | `tr_tr.json` | var |
| İngilizce | `en` | `en_us.json` | var |
| İspanyolca | `es` | `es_es.json` | yok |
| Fransızca | `fr` | `fr_fr.json` | yok |
| İtalyanca | `it` | `it_it.json` | yok |
| Almanca | `de` | `de_de.json` | yok |
| Flemenkçe | `nl` | `nl_nl.json` | yok |
| Bulgarca | `bg` | `bg_bg.json` | yok |
| Yunanca | `el` | `el_gr.json` | yok |

İngilizcede aksan (bölge) desteği de eklenebilir: örneğin Amerikan `en_us` ve İngiliz `en_gb` (color/colour gibi).
Hangi aksanların isteneceği iş başlarken kullanıcıya sorulacak.

## Yapılacaklar

- Uygulama: `src/i18n/tr.ts` ve `en.ts` yanına dil dosyaları; `pickLanguage()` şu an yalnızca tr/en biliyor. Eksik metin İngilizceye düşmeli.
- Ayarlar'da dil listesi (dillerin kendi adıyla); ilk açılışta Windows dili önerilsin.
- HUD: `client-mod/src/main/resources/assets/viento-hud/lang/`; oyun, dili kendi ayarından seçer. 1.8.9 ve 1.12.2 aynı dosyalardan üretiliyor.
- `document.documentElement.lang` seçilen dile göre ayarlanmalı (büyük harf kuralları; Yunancada da önemli).
- Yazı tipi Yunan ve Kiril harflerini gösteriyor mu, uzun Almanca/Flemenkçe metinler düğmelere sığıyor mu bakılmalı.
- Haberler (`news/news.json`), site ve README ayrı karar.
