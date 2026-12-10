-- Halı Saha Randevu Sistemi - veritabanı yapısı (MySQL 8)
-- Sadece tablolar, veri yok.
-- Çalıştırma: mysql -u root -p < veritabani/halisaha.sql
--   ya da Workbench'te dosyayı açıp hepsini çalıştır.

CREATE DATABASE IF NOT EXISTS halisaha
  DEFAULT CHARACTER SET utf8mb4
  COLLATE utf8mb4_turkish_ci;

USE halisaha;

-- 1) Konum tabloları
CREATE TABLE IF NOT EXISTS iller (
  id INT NOT NULL AUTO_INCREMENT,
  ad VARCHAR(100) NOT NULL,
  PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

CREATE TABLE IF NOT EXISTS ilceler (
  id INT NOT NULL AUTO_INCREMENT,
  il_id INT NOT NULL,
  ad VARCHAR(100) NOT NULL,
  PRIMARY KEY (id),
  KEY il_id (il_id),
  CONSTRAINT ilceler_ibfk_1 FOREIGN KEY (il_id) REFERENCES iller (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

CREATE TABLE IF NOT EXISTS mahalleler (
  id INT NOT NULL AUTO_INCREMENT,
  ilce_id INT NOT NULL,
  ad VARCHAR(150) NOT NULL,
  PRIMARY KEY (id),
  KEY ilce_id (ilce_id),
  CONSTRAINT mahalleler_ibfk_1 FOREIGN KEY (ilce_id) REFERENCES ilceler (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

-- 2) Kullanıcılar (rol: KULLANICI / ISLETME / ADMIN)
CREATE TABLE IF NOT EXISTS kullanicilar (
  id BIGINT NOT NULL AUTO_INCREMENT,
  ad_soyad VARCHAR(100) NOT NULL,
  eposta VARCHAR(150) NOT NULL,
  sifre VARCHAR(255) NOT NULL,
  telefon VARCHAR(20) DEFAULT NULL,
  rol ENUM('KULLANICI','ISLETME','ADMIN') NOT NULL DEFAULT 'KULLANICI',
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY eposta (eposta)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

-- 3) İşletmeler (admin onaylayana kadar BEKLEMEDE)
CREATE TABLE IF NOT EXISTS isletmeler (
  id BIGINT NOT NULL AUTO_INCREMENT,
  sahip_id BIGINT NOT NULL,
  ad VARCHAR(150) NOT NULL,
  aciklama TEXT,
  telefon VARCHAR(20) DEFAULT NULL,
  adres VARCHAR(255) DEFAULT NULL,
  mahalle_id INT NOT NULL,
  enlem DECIMAL(10,7) DEFAULT NULL,
  boylam DECIMAL(10,7) DEFAULT NULL,
  acilis_saati TIME NOT NULL DEFAULT '09:00:00',
  kapanis_saati TIME NOT NULL DEFAULT '24:00:00',
  blok_dakika INT NOT NULL DEFAULT 90,
  durum ENUM('BEKLEMEDE','ONAYLI','REDDEDILDI') NOT NULL DEFAULT 'BEKLEMEDE',
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY sahip_id (sahip_id),
  KEY mahalle_id (mahalle_id),
  CONSTRAINT isletmeler_ibfk_1 FOREIGN KEY (sahip_id) REFERENCES kullanicilar (id) ON DELETE CASCADE,
  CONSTRAINT isletmeler_ibfk_2 FOREIGN KEY (mahalle_id) REFERENCES mahalleler (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

CREATE TABLE IF NOT EXISTS isletme_fotograflari (
  id BIGINT NOT NULL AUTO_INCREMENT,
  isletme_id BIGINT NOT NULL,
  dosya_yolu VARCHAR(255) NOT NULL,
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY isletme_id (isletme_id),
  CONSTRAINT isletme_fotograflari_ibfk_1 FOREIGN KEY (isletme_id) REFERENCES isletmeler (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

CREATE TABLE IF NOT EXISTS sahalar (
  id BIGINT NOT NULL AUTO_INCREMENT,
  isletme_id BIGINT NOT NULL,
  ad VARCHAR(100) NOT NULL,
  fiyat DECIMAL(10,2) NOT NULL,
  aktif TINYINT(1) NOT NULL DEFAULT 1,
  PRIMARY KEY (id),
  KEY isletme_id (isletme_id),
  CONSTRAINT sahalar_ibfk_1 FOREIGN KEY (isletme_id) REFERENCES isletmeler (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

-- 4) Randevular
-- aktif_anahtar: AKTIF randevuda 1, iptal edilince NULL yapılır.
-- Böylece aynı saha + tarih + saatte sadece bir aktif randevu olabilir.
CREATE TABLE IF NOT EXISTS randevular (
  id BIGINT NOT NULL AUTO_INCREMENT,
  saha_id BIGINT NOT NULL,
  kullanici_id BIGINT NOT NULL,
  tarih DATE NOT NULL,
  baslangic TIME NOT NULL,
  bitis TIME NOT NULL,
  durum ENUM('AKTIF','KULLANICI_IPTAL','ISLETME_IPTAL') NOT NULL DEFAULT 'AKTIF',
  iptal_sebebi VARCHAR(255) DEFAULT NULL,
  aktif_anahtar TINYINT DEFAULT 1,
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY benzersiz_randevu (saha_id, tarih, baslangic, aktif_anahtar),
  KEY kullanici_id (kullanici_id),
  CONSTRAINT randevular_ibfk_1 FOREIGN KEY (saha_id) REFERENCES sahalar (id),
  CONSTRAINT randevular_ibfk_2 FOREIGN KEY (kullanici_id) REFERENCES kullanicilar (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

-- 5) Yorumlar (her randevuya en fazla bir yorum, puan 1-5)
CREATE TABLE IF NOT EXISTS yorumlar (
  id BIGINT NOT NULL AUTO_INCREMENT,
  randevu_id BIGINT NOT NULL,
  puan TINYINT NOT NULL,
  yorum TEXT,
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY randevu_id (randevu_id),
  CONSTRAINT yorumlar_ibfk_1 FOREIGN KEY (randevu_id) REFERENCES randevular (id) ON DELETE CASCADE,
  CONSTRAINT yorumlar_chk_1 CHECK (puan BETWEEN 1 AND 5)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

-- 6) Sohbet (kullanıcı - işletme arası)
CREATE TABLE IF NOT EXISTS sohbetler (
  id BIGINT NOT NULL AUTO_INCREMENT,
  kullanici_id BIGINT NOT NULL,
  isletme_id BIGINT NOT NULL,
  olusturma DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  UNIQUE KEY benzersiz_sohbet (kullanici_id, isletme_id),
  KEY isletme_id (isletme_id),
  CONSTRAINT sohbetler_ibfk_1 FOREIGN KEY (kullanici_id) REFERENCES kullanicilar (id) ON DELETE CASCADE,
  CONSTRAINT sohbetler_ibfk_2 FOREIGN KEY (isletme_id) REFERENCES isletmeler (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;

CREATE TABLE IF NOT EXISTS mesajlar (
  id BIGINT NOT NULL AUTO_INCREMENT,
  sohbet_id BIGINT NOT NULL,
  gonderen_id BIGINT NOT NULL,
  icerik TEXT NOT NULL,
  okundu TINYINT(1) NOT NULL DEFAULT 0,
  gonderim DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  PRIMARY KEY (id),
  KEY sohbet_id (sohbet_id),
  KEY gonderen_id (gonderen_id),
  CONSTRAINT mesajlar_ibfk_1 FOREIGN KEY (sohbet_id) REFERENCES sohbetler (id) ON DELETE CASCADE,
  CONSTRAINT mesajlar_ibfk_2 FOREIGN KEY (gonderen_id) REFERENCES kullanicilar (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_turkish_ci;
