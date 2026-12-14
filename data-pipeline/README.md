# Namaz Vakti — Statik Veri Boru Hattı (Aşama 1)

Bu dizin, Diyanet Awqat Salah API'sinden (`https://awqatsalah.diyanet.gov.tr`) yıllık namaz vakitlerini **kota korumalı** biçimde çekip doğrulayan ve ücretsiz **GitHub Pages** üzerinde statik JSON olarak yayınlayan Python betiklerini ve JSON şemalarını içerir.

## Güvenlik ve Kota Kuralları
- Kimlik bilgileri yalnızca GitHub Actions Secrets'ta (`DIYANET_USERNAME`, `DIYANET_PASSWORD`) tutulur; APK'da ve Git deposunda asla yer almaz.
- Her HTTP isteği gönderilmeden önce `.cache/quota_ledger.json` dosyasına yazılır; başarısız istekler de kotadan düşülür.
- `quota_ledger.json` dosyası GitHub Pages paketine dahil edilmez.
- Hiçbir token veya parola loglara yazdırılmaz (`SecretRedactingFilter`).

## Komutlar
```bash
# 1. Birim testlerini çalıştır (internetsiz)
python3 -m unittest discover -s data-pipeline/tests -v

# 2. Canlı API alan adlarını token sızdırmadan denetle
DIYANET_USERNAME=... DIYANET_PASSWORD=... \
  python3 data-pipeline/src/sync_prayer_times.py --inspect-schema --max-requests 5

# 3. Türkiye il/ilçe ağacını indir
python3 data-pipeline/src/sync_prayer_times.py --sync-places --output-dir public --max-requests 90

# 4. Yıllık vakitleri indir (ör. İstanbul 9541 için 2026)
python3 data-pipeline/src/sync_prayer_times.py --sync-year 2026 --city-ids 9541 --output-dir public

# 5. Üretilen tüm JSON dosyalarını çevrimdışı doğrula
python3 data-pipeline/src/sync_prayer_times.py --validate-dir public
```
