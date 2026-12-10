# Halı Saha Randevu Sistemi - Veritabanı

MySQL 8 veritabanı yapısı (sadece tablolar, veri yok).

## Kurulum

1. MySQL 8 açık olsun.
2. `veritabani/halisaha.sql` dosyasını çalıştır:
   - Workbench: dosyayı aç, hepsini çalıştır (şimşek simgesi).
   - Komut satırı: `mysql -u root -p < veritabani/halisaha.sql`
3. `halisaha` veritabanı 11 boş tabloyla oluşur.

Tablolar: iller, ilceler, mahalleler, kullanicilar, isletmeler,
isletme_fotograflari, sahalar, randevular, yorumlar, sohbetler, mesajlar.
