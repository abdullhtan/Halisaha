# Halı Saha Randevu Sistemi - Veritabanı

MySQL 8 veritabanı yapısı (sadece tablolar, veri yok).

## Kurulum

1. MySQL 8 açık olsun.
2. `veritabani/halisaha.sql` dosyasını çalıştır:
   - Workbench: dosyayı aç, hepsini çalıştır (şimşek simgesi).
   - Komut satırı (cmd veya bash): `mysql -u root -p --default-character-set=utf8mb4 < veritabani/halisaha.sql`
   - **PowerShell'de `Get-Content ... | mysql` kullanmayın:** Windows PowerShell 5 dosyayı ASCII gönderir,
     Türkçe harfler `?` olur. Bunun yerine: `mysql -u root -p --default-character-set=utf8mb4 -e "source veritabani/halisaha.sql"`
3. `halisaha` veritabanı 11 boş tabloyla oluşur.

Tablolar: iller, ilceler, mahalleler, kullanicilar, isletmeler,
isletme_fotograflari, sahalar, randevular, yorumlar, sohbetler, mesajlar.

---

# Uygulama (Spring Boot)

Java 21 + Spring Boot 4.1, ön yüz düz HTML/CSS/JavaScript, harita Leaflet + OpenStreetMap.
Veritabanı şeması **değiştirilmedi**, uygulama yukarıdaki `halisaha.sql` ile çalışır.

## Çalıştırma

1. Java 21 (JDK) kurulu olsun. Maven kurmaya gerek yok, proje kendi Maven'ını indirir (`mvnw`).
2. Veritabanını yukarıdaki gibi oluşturun, **ardından şu iki dosyayı da sırayla çalıştırın:**
   - `veritabani/baslangic_verisi.sql`: 81 il (id = plaka kodu) ve bir admin hesabı
   - `veritabani/konum_verisi.sql`: Türkiye'nin bütün ilçeleri (973) ve mahalle / köyleri (~73 bin, 3 MB)
   - (isteğe bağlı) `veritabani/ornek_isletmeler.sql`: İstanbul'da 5 onaylı örnek işletme, 12 saha ve fotoğrafları
     (`uploads/ornek/`, kaynaklar `uploads/ornek/KAYNAKLAR.txt`). İşletme hesaplarının şifresi `admin123`.

   Kaynak: [ayhanbaris/il-ilce-semt-mahalle-veritabani](https://github.com/ayhanbaris/il-ilce-semt-mahalle-veritabani) (2021, kamu malı).
   İşletme formunda il -> ilçe -> mahalle listeden seçilir. Seçilen yer haritada gösterilir; haritaya tıklanınca da
   listeler kendiliğinden dolar (OpenStreetMap Nominatim adres servisi kullanılır, internet gerekir).
3. MySQL şifrenizi verin. Ya `src/main/resources/application.properties` içindeki
   `spring.datasource.password` satırını değiştirin ya da ortam değişkeni verin:
   - PowerShell: `$env:DB_SIFRE = "sifreniz"`
   - (Kullanıcı adı `DB_KULLANICI`, adres `DB_URL`; varsayılanlar `root` ve `localhost:3306/halisaha`)
4. Proje klasöründe:
   - Windows: `.\mvnw.cmd spring-boot:run`
   - Mac/Linux: `./mvnw spring-boot:run`
5. Tarayıcıda: http://localhost:8080

İlk çalıştırma bağımlılıkları indirdiği için birkaç dakika sürer.

### Admin hesabı

`baslangic_verisi.sql` bir admin hesabı ekler: **admin@halisaha.com / admin123**.
Sitede admin olarak kayıt olunamaz (olsaydı herkes kendini admin yapabilirdi). Başka bir hesabı admin yapmak için:

```sql
UPDATE kullanicilar SET rol = 'ADMIN' WHERE eposta = '...';
```

Şifreler BCrypt ile saklanır. Elle `INSERT` ile eklenen düz metin şifrelerle giriş yapılamaz,
hesapları siteden kaydolarak açın.

## Sayfalar

| Adres | Ne |
|---|---|
| `/giris.html` | Giriş (rolüne göre yönlendirir) |
| `/isletme/basvuru.html` | İşletme başvurusu: hesap + işletme bilgileri + haritada konum |
| `/isletme/index.html` | Panel özeti: bugünkü randevular, aylık grafik, saat yoğunluğu, sahalar, en çok randevu alan kullanıcılar |
| `/isletme/randevular.html` | Günlük tablo (sahalar x saat blokları), liste/filtre, sebep yazarak iptal |
| `/isletme/sahalar.html` | Saha ekle, ad/fiyat değiştir, pasif yap, sil |
| `/isletme/mesajlar.html` | Kullanıcılarla sohbet (4 saniyede bir yenilenir) |
| `/isletme/yorumlar.html` | Ortalama puan, puan dağılımı, yorumlar |
| `/isletme/fotograflar.html` | Fotoğraf yükle / sil |
| `/isletme/bilgiler.html` | İşletme bilgileri, çalışma saatleri, blok süresi; `?yeni=1` ile ikinci işletme ekleme |
| `/admin/index.html` | İşletme başvurularını onaylama / reddetme |
| `/` | **Kullanıcı:** saha arama (il/ilçe/mahalle + metin), liste + harita, "Yakınımda" sıralaması |
| `/saha.html?id=` | **Kullanıcı:** işletme detayı, fotoğraflar, gün gün müsaitlik tablosu, randevu alma, yorumlar, mesaj |
| `/randevularim.html` | **Kullanıcı:** yaklaşan / geçmiş / iptal edilen randevular, iptal (3 saat kuralı), yorum yapma |
| `/mesajlarim.html` | **Kullanıcı:** işletmelerle sohbet (4 saniyede bir yenilenir) |
| `/kayit.html` | **Kullanıcı:** kayıt formu |

## Kod yapısı

```
src/main/java/com/halisaha/
  ortak/      Güvenlik ayarları, hata yönetimi, Saat ve BlokHesaplayici (iki taraf da kullanır)
  auth/       Giriş, çıkış, kayıt, işletme başvurusu   -> /api/auth/**
  konum/      İl / ilçe / mahalle listeleri            -> /api/konum/**
  isletme/    İşletme paneli API'leri                  -> /api/panel/**   (sadece rol = ISLETME)
  sohbet/     SohbetServisi (iki taraf da kullanır)
  admin/      İşletme onayı                            -> /api/admin/**   (sadece rol = ADMIN)
  kullanici/  Kullanıcı tarafı: arama/inceleme         -> GET /api/isletmeler/** (herkese açık)
              randevu, yorum, sohbet                   -> /api/kullanici/**     (sadece rol = KULLANICI)
src/main/resources/static/
  css/stil.css         Ortak stiller
  js/api.js            Ortak fetch yardımcısı (CSRF, hata, biçimlendirme). Her sayfa bunu yükler.
  js/tema.js           Aydınlık/karanlık tema ve sağ üstteki tema düğmesi. Her sayfanın <head> kısmında yüklenir.
  js/isletme/*.js      İşletme paneli
  js/kullanici/*.js    Kullanıcı tarafı (ust.js: ortak üst menü)
  css/kullanici.css    Kullanıcı tarafı stilleri
  isletme/*.html, admin/, giris.html, index.html
```

SQL sorguları JdbcTemplate ile **elle yazıldı** (JPA kullanılmadı), raporda gösterilebilir.

## Kullanıcı tarafını yapacak arkadaş için

- **Giriş/kayıt hazır.** Kullanıcı kaydı: `POST /api/auth/kayit` `{adSoyad, eposta, sifre, telefon}`
  (kayıttan sonra oturum açılmış olur). Giriş yapan kişi: `GET /api/auth/ben`. Kayıt formu sayfası henüz yok.
- **Yeni API'leri `/api/...` altına ekleyin** (örn. `/api/kullanici/...`, herkese açık arama için `/api/isletmeler/...`).
  `/api/**` varsayılan olarak giriş ister. Giriş istemeyecek adresleri
  `ortak/GuvenlikAyarlari.java` içindeki `permitAll()` satırına ekleyin.
- Controller'da giriş yapan kullanıcı: `@AuthenticationPrincipal OturumKullanici ben` → `ben.getId()`.
- **Tema:** Yeni sayfalarda `<head>` içine stil.css'ten hemen sonra `<script src="/js/tema.js"></script>` ekleyin.
  Renkleri sabit yazmayın, `stil.css` başındaki değişkenleri kullanın (`var(--yuzey)`, `var(--metin)` ...);
  karanlık tema o değişkenleri değiştirerek çalışıyor. Kullanıcı tarafı telefona uygun (responsive) olmalı;
  `<meta name="viewport" ...>` satırını unutmayın.
- **Ön yüzde `js/api.js` kullanın.** `Api.get/post/put/sil` CSRF başlığını kendisi ekler.
  `fetch` ile doğrudan POST atarsanız 403 alırsınız.
  Kullanıcıdan gelen her yazıyı HTML'e `esc()` ile koyun.
- **Boş saatleri gösterirken `ortak/BlokHesaplayici.bloklar(acilis, kapanis, blokDakika)` kullanın.**
  İşletme paneli de aynı blokları gösteriyor. Randevu eklerken `gecerliBlokMu(...)` ile kontrol edin.
  Aynı saate ikinci aktif randevuyu veritabanındaki UNIQUE kısıtı zaten engelliyor
  (`DuplicateKeyException` yakalayıp "bu saat dolu" deyin).
- **TIME sütunlarını `rs.getString(...)` ile okuyup `Saat.dakika(...)` ile çevirin.** `kapanis_saati`
  varsayılanı `24:00:00` ve Java'nın `LocalTime` sınıfı 24:00'ı gösteremiyor, `getTime`/`LocalTime` hata verir.
- İşletme iptali `randevular.durum = 'ISLETME_IPTAL'` ve `iptal_sebebi` ile kaydediliyor. Kullanıcıya gösterin.
  Kullanıcı iptalinde `durum = 'KULLANICI_IPTAL'` **ve `aktif_anahtar = NULL`** yapın, yoksa saat tekrar alınamaz.
- Sohbet: `sohbet/SohbetServisi` içinde `sohbetBulVeyaAc(kullaniciId, isletmeId)`,
  `mesajlar(sohbetId, benId, sonId)` ve `gonder(...)` hazır. Kullanıcı tarafı için sadece controller yazmanız yeterli.
- Kullanıcılara sadece `durum = 'ONAYLI'` işletmeleri ve `aktif = 1` sahaları gösterin.
- Fotoğraflar: `isletme_fotograflari.dosya_yolu` örn. `uploads/isletme1/x.jpg`, tarayıcıda `/` + dosya_yolu adresinden açılır.
- Giriş sonrası KULLANICI rolü `/` adresine gider (`giris.html` içindeki `HEDEF`).

## Kullanıcı tarafı (yapıldı)

| API | Ne |
|---|---|
| `GET /api/isletmeler?ilId=&ilceId=&mahalleId=&q=` | Onaylı işletmeler: en düşük fiyat, saha sayısı, ortalama puan, kapak fotoğrafı |
| `GET /api/isletmeler/{id}` | Detay: aktif sahalar, fotoğraflar, puan |
| `GET /api/isletmeler/{id}/musaitlik?tarih=` | Her aktif sahanın blokları: `BOS` / `DOLU` / `GECMIS` |
| `GET /api/isletmeler/{id}/yorumlar` | Yorumlar (kullanıcı adı "Ahmet Y." şeklinde) |
| `POST /api/kullanici/randevular` `{sahaId, tarih, baslangic}` | Randevu al |
| `GET /api/kullanici/randevular` | Randevularım |
| `POST /api/kullanici/randevular/{id}/iptal` | Kullanıcı iptali (başlangıca 3 saatten fazla varsa) |
| `POST /api/kullanici/randevular/{id}/yorum` `{puan, yorum}` | Bitmiş randevuya bir kez yorum |
| `POST /api/kullanici/isletmeler/{id}/sohbet` | Sohbeti bul ya da aç → `{sohbetId}` |
| `GET/POST /api/kullanici/sohbetler/...` | Sohbet listesi, mesajlar, gönderme (SohbetServisi) |

Randevu kuralları (`KullaniciRandevuController.randevuAl`):
- Saha aktif, işletme `ONAYLI`; tarih bugün ile 30 gün sonrası arasında; saat geçmemiş.
- Saat işletmenin bloklarından biri olmalı (`BlokHesaplayici.gecerliBlokMu`).
- Saha satırı `SELECT ... FOR UPDATE` ile kilitlenir, sonra o sahada **saat aralığı kesişen** aktif randevu var mı bakılır.
  Son güvence UNIQUE kısıtı (`DuplicateKeyException` → "bu saat az önce doldu").
- Ödeme yok, ücret sahada ödenir (sayfada yazıyor).
