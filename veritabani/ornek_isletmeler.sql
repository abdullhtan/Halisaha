USE halisaha;
SET NAMES utf8mb4;

INSERT IGNORE INTO kullanicilar (ad_soyad, eposta, sifre, telefon, rol) VALUES
('Murat Aydın',   'murat.aydin@bostanciarena.com',  '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05321234501', 'ISLETME'),
('Serkan Yılmaz', 'serkan@ortakoygolpark.com',      '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05331234502', 'ISLETME'),
('Hakan Polat',   'hakan@batikentspor.com',         '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05421234503', 'ISLETME'),
('Emre Kurt',     'emre@bostanlisahil.com',         '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05051234504', 'ISLETME'),
('Okan Şimşek',   'okan@gorukleyildiz.com',         '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05361234505', 'ISLETME');

INSERT INTO isletmeler (sahip_id, ad, aciklama, telefon, adres, mahalle_id, enlem, boylam, acilis_saati, kapanis_saati, blok_dakika, durum)
SELECT k.id, x.ad, x.aciklama, x.telefon, x.adres, m.id, x.enlem, x.boylam, x.acilis, x.kapanis, x.blok, 'ONAYLI'
FROM (
  SELECT 'murat.aydin@bostanciarena.com' AS eposta, 'Bostancı Arena Halı Saha' AS ad,
         'Biri kapalı ikisi açık 3 sahamız var. Duş, soyunma odası ve kafeterya mevcut. Krampon ve yelek kiralanır.' AS aciklama,
         '02163801122' AS telefon, 'Bağdat Cd. Bostancı Sk. No:18' AS adres, 34 AS il, 'Kadıköy' AS ilce, 'Bostancı Mahallesi' AS mahalle,
         40.9579000 AS enlem, 29.0952000 AS boylam, '09:00:00' AS acilis, '24:00:00' AS kapanis, 60 AS blok
  UNION ALL SELECT 'serkan@ortakoygolpark.com', 'Ortaköy Gol Park',
         'Çatı katında 2 kapalı saha. Yeni nesil suni çim, LED aydınlatma. Otopark sınırlıdır.',
         '02122274455', 'Muallim Naci Cd. No:64', 34, 'Beşiktaş', 'Ortaköy Mahallesi',
         41.0489000, 29.0263000, '10:00:00', '24:00:00', 60
  UNION ALL SELECT 'hakan@batikentspor.com', 'Batıkent Spor Tesisleri',
         '3 saha, ücretsiz otopark ve duş. Hafta içi gündüz saatlerinde öğrenci indirimi var.',
         '03122556677', 'Batı Bulvarı No:112', 6, 'Yenimahalle', 'Batı Sitesi Mahallesi',
         39.9631000, 32.7412000, '09:00:00', '24:00:00', 90
  UNION ALL SELECT 'emre@bostanlisahil.com', 'Bostanlı Sahil Halı Saha',
         'Sahile 200 metre. 2 açık saha, yaz akşamları serin. Maç sonrası çay ikramı.',
         '02323368899', 'Cemal Gürsel Cd. No:401', 35, 'Karşıyaka', 'Bostanlı Mahallesi',
         38.4604000, 27.0948000, '09:00:00', '24:00:00', 60
  UNION ALL SELECT 'okan@gorukleyildiz.com', 'Görükle Yıldız Spor',
         'Üniversiteye yakın, 2 saha. Öğrenci kartı ile gündüz saatlerinde indirim.',
         '02244421100', 'Atatürk Cd. No:27', 16, 'Nilüfer', 'Görükle Mahallesi',
         40.2257000, 28.8743000, '10:00:00', '23:00:00', 60
) x
JOIN kullanicilar k ON k.eposta = x.eposta
JOIN ilceler ic ON ic.il_id = x.il AND ic.ad = x.ilce
JOIN mahalleler m ON m.ilce_id = ic.id AND m.ad = x.mahalle
WHERE NOT EXISTS (SELECT 1 FROM isletmeler i2 WHERE i2.ad = x.ad);

INSERT INTO sahalar (isletme_id, ad, fiyat, aktif)
SELECT i.id, x.saha, x.fiyat, 1
FROM (
  SELECT 'Bostancı Arena Halı Saha' AS isletme, 'Kapalı Saha' AS saha, 1300.00 AS fiyat
  UNION ALL SELECT 'Bostancı Arena Halı Saha', 'Açık Saha 1', 1100.00
  UNION ALL SELECT 'Bostancı Arena Halı Saha', 'Açık Saha 2', 1100.00
  UNION ALL SELECT 'Ortaköy Gol Park', 'Saha A', 1500.00
  UNION ALL SELECT 'Ortaköy Gol Park', 'Saha B', 1500.00
  UNION ALL SELECT 'Batıkent Spor Tesisleri', 'Saha 1', 900.00
  UNION ALL SELECT 'Batıkent Spor Tesisleri', 'Saha 2', 900.00
  UNION ALL SELECT 'Batıkent Spor Tesisleri', 'Kapalı Saha', 1050.00
  UNION ALL SELECT 'Bostanlı Sahil Halı Saha', 'Saha 1', 1000.00
  UNION ALL SELECT 'Bostanlı Sahil Halı Saha', 'Saha 2', 1000.00
  UNION ALL SELECT 'Görükle Yıldız Spor', 'Büyük Saha', 850.00
  UNION ALL SELECT 'Görükle Yıldız Spor', 'Küçük Saha', 700.00
) x
JOIN isletmeler i ON i.ad = x.isletme
WHERE NOT EXISTS (SELECT 1 FROM sahalar s2 WHERE s2.isletme_id = i.id AND s2.ad = x.saha);
