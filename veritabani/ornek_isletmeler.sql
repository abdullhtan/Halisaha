USE halisaha;
SET NAMES utf8mb4;

INSERT IGNORE INTO kullanicilar (ad_soyad, eposta, sifre, telefon, rol) VALUES
('Murat Aydın',   'murat.aydin@bostanciarena.com',  '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05321234501', 'ISLETME'),
('Serkan Yılmaz', 'serkan@ortakoygolpark.com',      '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05331234502', 'ISLETME'),
('Hakan Polat',   'hakan@atasehirspor.com',          '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05421234503', 'ISLETME'),
('Emre Kurt',     'emre@yesilkoysahil.com',         '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05051234504', 'ISLETME'),
('Okan Şimşek',   'okan@goztepeyildiz.com',         '$2a$10$WdyVhfhnqETyvqJzhahTCuscFpik.VSQD1axAovKPOMLVp4MDpT5a', '05361234505', 'ISLETME');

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
  UNION ALL SELECT 'hakan@atasehirspor.com', 'Ataşehir Spor Tesisleri',
         '3 saha, ücretsiz otopark ve duş. Hafta içi gündüz saatlerinde öğrenci indirimi var.',
         '02164556677', 'Begonya Sk. No:14', 34, 'Ataşehir', 'Barbaros Mahallesi',
         40.9921000, 29.1069000, '09:00:00', '24:00:00', 90
  UNION ALL SELECT 'emre@yesilkoysahil.com', 'Yeşilköy Sahil Halı Saha',
         'Sahile 200 metre. 2 açık saha, yaz akşamları serin. Maç sonrası çay ikramı.',
         '02126638899', 'İstasyon Cd. No:41', 34, 'Bakırköy', 'Yeşilköy Mahallesi',
         40.9622000, 28.8268000, '09:00:00', '24:00:00', 60
  UNION ALL SELECT 'okan@goztepeyildiz.com', 'Göztepe Yıldız Spor',
         'Üniversiteye yakın, 2 saha. Öğrenci kartı ile gündüz saatlerinde indirim.',
         '02163421100', 'Fahrettin Kerim Gökay Cd. No:27', 34, 'Kadıköy', 'Göztepe Mahallesi',
         40.9794000, 29.0617000, '10:00:00', '23:00:00', 60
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
  UNION ALL SELECT 'Ataşehir Spor Tesisleri', 'Saha 1', 900.00
  UNION ALL SELECT 'Ataşehir Spor Tesisleri', 'Saha 2', 900.00
  UNION ALL SELECT 'Ataşehir Spor Tesisleri', 'Kapalı Saha', 1050.00
  UNION ALL SELECT 'Yeşilköy Sahil Halı Saha', 'Saha 1', 1000.00
  UNION ALL SELECT 'Yeşilköy Sahil Halı Saha', 'Saha 2', 1000.00
  UNION ALL SELECT 'Göztepe Yıldız Spor', 'Büyük Saha', 850.00
  UNION ALL SELECT 'Göztepe Yıldız Spor', 'Küçük Saha', 700.00
) x
JOIN isletmeler i ON i.ad = x.isletme
WHERE NOT EXISTS (SELECT 1 FROM sahalar s2 WHERE s2.isletme_id = i.id AND s2.ad = x.saha);

INSERT INTO isletme_fotograflari (isletme_id, dosya_yolu)
SELECT i.id, x.yol
FROM (
  SELECT 'Bostancı Arena Halı Saha' AS isletme, 'uploads/ornek/bostanci-arena-1.jpg' AS yol
  UNION ALL SELECT 'Bostancı Arena Halı Saha', 'uploads/ornek/bostanci-arena-2.jpg'
  UNION ALL SELECT 'Ortaköy Gol Park', 'uploads/ornek/ortakoy-gol-park-1.jpg'
  UNION ALL SELECT 'Ortaköy Gol Park', 'uploads/ornek/ortakoy-gol-park-2.jpg'
  UNION ALL SELECT 'Ataşehir Spor Tesisleri', 'uploads/ornek/atasehir-spor-1.jpg'
  UNION ALL SELECT 'Ataşehir Spor Tesisleri', 'uploads/ornek/atasehir-spor-2.jpg'
  UNION ALL SELECT 'Yeşilköy Sahil Halı Saha', 'uploads/ornek/yesilkoy-sahil-1.jpg'
  UNION ALL SELECT 'Göztepe Yıldız Spor', 'uploads/ornek/goztepe-yildiz-1.jpg'
  UNION ALL SELECT 'Göztepe Yıldız Spor', 'uploads/ornek/goztepe-yildiz-2.jpg'
) x
JOIN isletmeler i ON i.ad = x.isletme
WHERE NOT EXISTS (SELECT 1 FROM isletme_fotograflari f2 WHERE f2.dosya_yolu = x.yol);
