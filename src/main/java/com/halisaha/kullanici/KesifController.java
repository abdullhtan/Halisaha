package com.halisaha.kullanici;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.isletme.Isletme;
import com.halisaha.isletme.IsletmeDeposu;
import com.halisaha.ortak.BlokHesaplayici;
import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.Saat;

/**
 * Kullanıcı tarafı: işletmeleri arama ve inceleme. Giriş istemez (GuvenlikAyarlari'nda GET için permitAll).
 * Sadece durum = 'ONAYLI' işletmeler ve aktif = 1 sahalar gösterilir.
 *
 * GET /api/isletmeler?ilId=&ilceId=&mahalleId=&q=      arama (harita + liste)
 * GET /api/isletmeler/{id}                              işletme detayı (sahalar, fotoğraflar, puan)
 * GET /api/isletmeler/{id}/musaitlik?tarih=2026-12-20   o gün her sahanın blokları: BOS / DOLU / GECMIS
 * GET /api/isletmeler/{id}/yorumlar                     yorumlar
 */
@RestController
@RequestMapping("/api/isletmeler")
public class KesifController {

    /** Kullanıcı en fazla bu kadar gün sonrası için randevu alabilir. */
    public static final int EN_FAZLA_GUN = 30;

    public record IsletmeOzet(long id, String ad, String adres, String mahalle, String ilce, String il,
                              BigDecimal enlem, BigDecimal boylam, BigDecimal enDusukFiyat, int sahaSayisi,
                              BigDecimal ortalamaPuan, int yorumSayisi, String kapak) {
    }

    public record Saha(long id, String ad, BigDecimal fiyat) {
    }

    public record BlokDurumu(String baslangic, String bitis, String durum) {
    }

    public record SahaMusaitlik(long id, String ad, BigDecimal fiyat, List<BlokDurumu> bloklar) {
    }

    public record Yorum(long id, int puan, String yorum, LocalDateTime olusturma, String kullanici, String saha) {
    }

    /** Puan ve yorum sayısı alt sorguları: yorum -> randevu -> saha -> işletme. */
    private static final String PUAN_ALT_SORGULARI = """
            (SELECT ROUND(AVG(y.puan), 1) FROM yorumlar y
               JOIN randevular r ON r.id = y.randevu_id
               JOIN sahalar s2 ON s2.id = r.saha_id
              WHERE s2.isletme_id = i.id) AS ortalama_puan,
            (SELECT COUNT(*) FROM yorumlar y
               JOIN randevular r ON r.id = y.randevu_id
               JOIN sahalar s2 ON s2.id = r.saha_id
              WHERE s2.isletme_id = i.id) AS yorum_sayisi
            """;

    private final JdbcTemplate jdbc;
    private final IsletmeDeposu isletmeDeposu;

    public KesifController(JdbcTemplate jdbc, IsletmeDeposu isletmeDeposu) {
        this.jdbc = jdbc;
        this.isletmeDeposu = isletmeDeposu;
    }

    @GetMapping
    public List<IsletmeOzet> ara(@RequestParam(required = false) Integer ilId,
                                 @RequestParam(required = false) Integer ilceId,
                                 @RequestParam(required = false) Integer mahalleId,
                                 @RequestParam(required = false) String q) {
        StringBuilder sql = new StringBuilder("""
                SELECT i.id, i.ad, i.adres, i.enlem, i.boylam,
                       m.ad AS mahalle, ilce.ad AS ilce, il.ad AS il,
                       (SELECT MIN(s.fiyat) FROM sahalar s WHERE s.isletme_id = i.id AND s.aktif = 1) AS en_dusuk_fiyat,
                       (SELECT COUNT(*) FROM sahalar s WHERE s.isletme_id = i.id AND s.aktif = 1) AS saha_sayisi,
                       (SELECT f.dosya_yolu FROM isletme_fotograflari f WHERE f.isletme_id = i.id ORDER BY f.id LIMIT 1) AS kapak,
                """).append(PUAN_ALT_SORGULARI).append("""
                FROM isletmeler i
                JOIN mahalleler m ON m.id = i.mahalle_id
                JOIN ilceler ilce ON ilce.id = m.ilce_id
                JOIN iller il     ON il.id = ilce.il_id
                WHERE i.durum = 'ONAYLI'
                """);
        List<Object> parametreler = new ArrayList<>();
        if (mahalleId != null) {
            sql.append(" AND m.id = ?");
            parametreler.add(mahalleId);
        } else if (ilceId != null) {
            sql.append(" AND ilce.id = ?");
            parametreler.add(ilceId);
        } else if (ilId != null) {
            sql.append(" AND il.id = ?");
            parametreler.add(ilId);
        }
        if (q != null && !q.isBlank()) {
            String desen = "%" + q.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
            sql.append(" AND (i.ad LIKE ? OR i.adres LIKE ? OR m.ad LIKE ? OR ilce.ad LIKE ?)");
            parametreler.add(desen);
            parametreler.add(desen);
            parametreler.add(desen);
            parametreler.add(desen);
        }
        sql.append(" ORDER BY ortalama_puan DESC, i.ad LIMIT 300");

        return jdbc.query(sql.toString(), (rs, n) -> new IsletmeOzet(
                rs.getLong("id"), rs.getString("ad"), rs.getString("adres"),
                rs.getString("mahalle"), rs.getString("ilce"), rs.getString("il"),
                rs.getBigDecimal("enlem"), rs.getBigDecimal("boylam"),
                rs.getBigDecimal("en_dusuk_fiyat"), rs.getInt("saha_sayisi"),
                rs.getBigDecimal("ortalama_puan"), rs.getInt("yorum_sayisi"),
                rs.getString("kapak")), parametreler.toArray());
    }

    @GetMapping("/{id}")
    public Map<String, Object> detay(@PathVariable long id) {
        Isletme i = onayliIsletme(id);

        List<String> fotograflar = jdbc.query(
                "SELECT dosya_yolu FROM isletme_fotograflari WHERE isletme_id = ? ORDER BY id",
                (rs, n) -> "/" + rs.getString(1), id);

        Map<String, Object> puan = jdbc.queryForMap("SELECT " + PUAN_ALT_SORGULARI
                + " FROM isletmeler i WHERE i.id = ?", id);

        Map<String, Object> cevap = new LinkedHashMap<>();
        cevap.put("id", i.id());
        cevap.put("ad", i.ad());
        cevap.put("aciklama", i.aciklama());
        cevap.put("telefon", i.telefon());
        cevap.put("adres", i.adres());
        cevap.put("mahalle", i.mahalle());
        cevap.put("ilce", i.ilce());
        cevap.put("il", i.il());
        cevap.put("enlem", i.enlem());
        cevap.put("boylam", i.boylam());
        cevap.put("acilisSaati", i.acilisSaati());
        cevap.put("kapanisSaati", i.kapanisSaati());
        cevap.put("blokDakika", i.blokDakika());
        cevap.put("sahalar", aktifSahalar(id));
        cevap.put("fotograflar", fotograflar);
        cevap.put("ortalamaPuan", puan.get("ortalama_puan"));
        cevap.put("yorumSayisi", puan.get("yorum_sayisi"));
        cevap.put("enFazlaGun", EN_FAZLA_GUN);
        return cevap;
    }

    /**
     * Bir günün müsaitlik tablosu. Bloklar işletme paneliyle aynı yerden (BlokHesaplayici) gelir.
     * Bir blok, o sahada onunla çakışan AKTIF bir randevu varsa DOLU sayılır (sadece aynı başlangıç değil,
     * saat aralığı kesişmesi kontrol edilir).
     */
    @GetMapping("/{id}/musaitlik")
    public Map<String, Object> musaitlik(@PathVariable long id,
                                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tarih) {
        Isletme i = onayliIsletme(id);
        LocalDate gun = tarih != null ? tarih : Saat.bugun();
        tarihKontrol(gun);

        var bloklar = BlokHesaplayici.bloklar(i.acilisDakika(), i.kapanisDakika(), i.blokDakika());

        // O gün bu işletmenin aktif randevuları: [sahaId, baslangic, bitis]
        List<long[]> doluAraliklar = jdbc.query("""
                SELECT r.saha_id, r.baslangic, r.bitis
                FROM randevular r
                JOIN sahalar s ON s.id = r.saha_id
                WHERE s.isletme_id = ? AND r.tarih = ? AND r.durum = 'AKTIF'
                """,
                (rs, n) -> new long[] {rs.getLong("saha_id"),
                        Saat.dakika(rs.getString("baslangic")), Saat.dakika(rs.getString("bitis"))},
                id, gun);

        List<SahaMusaitlik> sahalar = new ArrayList<>();
        for (Saha s : aktifSahalar(id)) {
            List<BlokDurumu> durumlar = new ArrayList<>();
            for (var b : bloklar) {
                boolean dolu = doluAraliklar.stream().anyMatch(r -> r[0] == s.id()
                        && r[1] < b.bitis() && b.baslangic() < r[2]);
                String durum = !Saat.gelecekteMi(gun, b.baslangic()) ? "GECMIS" : dolu ? "DOLU" : "BOS";
                durumlar.add(new BlokDurumu(b.baslangicMetin(), b.bitisMetin(), durum));
            }
            sahalar.add(new SahaMusaitlik(s.id(), s.ad(), s.fiyat(), durumlar));
        }

        Map<String, Object> cevap = new LinkedHashMap<>();
        cevap.put("tarih", gun);
        cevap.put("bloklar", bloklar.stream()
                .map(b -> Map.of("baslangic", b.baslangicMetin(), "bitis", b.bitisMetin())).toList());
        cevap.put("sahalar", sahalar);
        return cevap;
    }

    @GetMapping("/{id}/yorumlar")
    public List<Yorum> yorumlar(@PathVariable long id) {
        onayliIsletme(id);
        return jdbc.query("""
                SELECT y.id, y.puan, y.yorum, y.olusturma, k.ad_soyad, s.ad AS saha
                FROM yorumlar y
                JOIN randevular r   ON r.id = y.randevu_id
                JOIN sahalar s      ON s.id = r.saha_id
                JOIN kullanicilar k ON k.id = r.kullanici_id
                WHERE s.isletme_id = ?
                ORDER BY y.olusturma DESC
                LIMIT 100
                """,
                (rs, n) -> new Yorum(rs.getLong("id"), rs.getInt("puan"), rs.getString("yorum"),
                        rs.getTimestamp("olusturma").toLocalDateTime(),
                        kisaAd(rs.getString("ad_soyad")), rs.getString("saha")),
                id);
    }

    // ---------- yardımcılar (KullaniciRandevuController da kullanır) ----------

    Isletme onayliIsletme(long id) {
        return isletmeDeposu.bul(id)
                .filter(i -> "ONAYLI".equals(i.durum()))
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("İşletme bulunamadı."));
    }

    static void tarihKontrol(LocalDate gun) {
        LocalDate bugun = Saat.bugun();
        if (gun.isBefore(bugun)) {
            throw IsKuraliHatasi.gecersiz("Geçmiş bir tarih seçilemez.");
        }
        if (gun.isAfter(bugun.plusDays(EN_FAZLA_GUN))) {
            throw IsKuraliHatasi.gecersiz("En fazla " + EN_FAZLA_GUN + " gün sonrası için randevu alınabilir.");
        }
    }

    private List<Saha> aktifSahalar(long isletmeId) {
        return jdbc.query("SELECT id, ad, fiyat FROM sahalar WHERE isletme_id = ? AND aktif = 1 ORDER BY ad",
                (rs, n) -> new Saha(rs.getLong("id"), rs.getString("ad"), rs.getBigDecimal("fiyat")), isletmeId);
    }

    /** "Ahmet Yılmaz" -> "Ahmet Y." (yorumlarda tam soyad gösterilmez). */
    static String kisaAd(String adSoyad) {
        if (adSoyad == null || adSoyad.isBlank()) {
            return "Kullanıcı";
        }
        String[] p = adSoyad.strip().split("\\s+");
        return p.length == 1 ? p[0] : p[0] + " " + p[p.length - 1].charAt(0) + ".";
    }
}
