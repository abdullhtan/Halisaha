package com.halisaha.isletme;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.OturumKullanici;
import com.halisaha.ortak.Saat;

@RestController
@RequestMapping("/api/panel/isletmeler/{isletmeId}")
public class IstatistikController {

    private final JdbcTemplate jdbc;
    private final IsletmeServisi isletmeler;

    public IstatistikController(JdbcTemplate jdbc, IsletmeServisi isletmeler) {
        this.jdbc = jdbc;
        this.isletmeler = isletmeler;
    }

    @GetMapping("/ozet")
    public Map<String, Object> ozet(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        LocalDate bugun = Saat.bugun();
        YearMonth buAy = YearMonth.from(bugun);

        Map<String, Object> cevap = new LinkedHashMap<>();

        // Paneldeki özet kartlar: bugünkü, ileri tarihli ve bu ayki randevu, bu ayki gelir, ortalama puan, yorum sayısı, okunmamış mesaj, aktif saha (hepsi alt sorgu)
        cevap.put("kartlar", jdbc.queryForMap("""
                SELECT
                  (SELECT COUNT(*) FROM randevular r JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ? AND r.durum = 'AKTIF' AND r.tarih = ?) AS bugunRandevu,
                  (SELECT COUNT(*) FROM randevular r JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ? AND r.durum = 'AKTIF' AND r.tarih > ?) AS ileriRandevu,
                  (SELECT COUNT(*) FROM randevular r JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ? AND r.durum = 'AKTIF' AND r.tarih BETWEEN ? AND ?) AS buAyRandevu,
                  (SELECT COALESCE(SUM(s.fiyat), 0) FROM randevular r JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ? AND r.durum = 'AKTIF' AND r.tarih BETWEEN ? AND ?) AS buAyGelir,
                  (SELECT ROUND(AVG(y.puan), 2) FROM yorumlar y
                    JOIN randevular r ON r.id = y.randevu_id JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ?) AS ortalamaPuan,
                  (SELECT COUNT(*) FROM yorumlar y
                    JOIN randevular r ON r.id = y.randevu_id JOIN sahalar s ON s.id = r.saha_id
                    WHERE s.isletme_id = ?) AS yorumSayisi,
                  (SELECT COUNT(*) FROM mesajlar m JOIN sohbetler so ON so.id = m.sohbet_id
                    WHERE so.isletme_id = ? AND m.okundu = 0 AND m.gonderen_id = so.kullanici_id) AS okunmamisMesaj,
                  (SELECT COUNT(*) FROM sahalar s WHERE s.isletme_id = ? AND s.aktif = 1) AS aktifSaha
                """,
                isletmeId, bugun,
                isletmeId, bugun,
                isletmeId, buAy.atDay(1), buAy.atEndOfMonth(),
                isletmeId, buAy.atDay(1), buAy.atEndOfMonth(),
                isletmeId, isletmeId, isletmeId, isletmeId));

        YearMonth ilkAy = buAy.minusMonths(5);
        // Son 6 ayın aylık randevu, iptal ve gelir toplamları (GROUP BY ay)
        List<Map<String, Object>> aylar = jdbc.queryForList("""
                SELECT DATE_FORMAT(r.tarih, '%Y-%m') AS ay,
                       SUM(r.durum = 'AKTIF') AS aktif,
                       SUM(r.durum = 'KULLANICI_IPTAL') AS kullaniciIptal,
                       SUM(r.durum = 'ISLETME_IPTAL') AS isletmeIptal,
                       SUM(CASE WHEN r.durum = 'AKTIF' THEN s.fiyat ELSE 0 END) AS gelir
                FROM randevular r
                JOIN sahalar s ON s.id = r.saha_id
                WHERE s.isletme_id = ? AND r.tarih BETWEEN ? AND ?
                GROUP BY DATE_FORMAT(r.tarih, '%Y-%m')
                ORDER BY ay
                """, isletmeId, ilkAy.atDay(1), buAy.atEndOfMonth());
        List<Map<String, Object>> aylik = new ArrayList<>();
        for (YearMonth ay = ilkAy; !ay.isAfter(buAy); ay = ay.plusMonths(1)) {
            String anahtar = ay.toString();
            Map<String, Object> satir = aylar.stream().filter(m -> anahtar.equals(m.get("ay"))).findFirst()
                    .orElse(Map.of("ay", anahtar, "aktif", 0, "kullaniciIptal", 0, "isletmeIptal", 0, "gelir", BigDecimal.ZERO));
            aylik.add(satir);
        }
        cevap.put("aylik", aylik);

        // Hangi saatte kaç randevu alınmış
        cevap.put("saatler", jdbc.queryForList("""
                SELECT TIME_FORMAT(r.baslangic, '%H:%i') AS saat, COUNT(*) AS adet
                FROM randevular r
                JOIN sahalar s ON s.id = r.saha_id
                WHERE s.isletme_id = ? AND r.durum = 'AKTIF'
                GROUP BY r.baslangic
                ORDER BY r.baslangic
                """, isletmeId));

        // Saha bazında randevu sayısı ve gelir
        cevap.put("sahalar", jdbc.queryForList("""
                SELECT s.ad, s.aktif, COUNT(r.id) AS randevu, COALESCE(SUM(s.fiyat * (r.id IS NOT NULL)), 0) AS gelir
                FROM sahalar s
                LEFT JOIN randevular r ON r.saha_id = s.id AND r.durum = 'AKTIF'
                WHERE s.isletme_id = ?
                GROUP BY s.id, s.ad, s.aktif
                ORDER BY randevu DESC, s.ad
                """, isletmeId));

        // En çok randevu alan 10 müşteri
        cevap.put("enCokRandevu", jdbc.queryForList("""
                SELECT k.ad_soyad AS adSoyad, k.telefon, COUNT(*) AS randevu,
                       DATE_FORMAT(MAX(r.tarih), '%Y-%m-%d') AS sonRandevu
                FROM randevular r
                JOIN sahalar s      ON s.id = r.saha_id
                JOIN kullanicilar k ON k.id = r.kullanici_id
                WHERE s.isletme_id = ? AND r.durum = 'AKTIF'
                GROUP BY k.id, k.ad_soyad, k.telefon
                ORDER BY randevu DESC, MAX(TIMESTAMP(r.tarih, r.baslangic)) DESC, k.ad_soyad ASC
                LIMIT 10
                """, isletmeId));

        return cevap;
    }

    @GetMapping("/yorumlar")
    public Map<String, Object> yorumlar(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        // İşletmeye yapılan tüm yorumlar, yorumu yapan kişi ve saha ile
        List<Map<String, Object>> liste = jdbc.queryForList("""
                SELECT y.id, y.puan, y.yorum, y.olusturma,
                       k.ad_soyad AS kullaniciAd, s.ad AS saha, DATE_FORMAT(r.tarih, '%Y-%m-%d') AS randevuTarihi
                FROM yorumlar y
                JOIN randevular r   ON r.id = y.randevu_id
                JOIN sahalar s      ON s.id = r.saha_id
                JOIN kullanicilar k ON k.id = r.kullanici_id
                WHERE s.isletme_id = ?
                ORDER BY y.olusturma DESC
                """, isletmeId);

        Map<Integer, Integer> dagilim = new LinkedHashMap<>();
        for (int p = 5; p >= 1; p--) {
            dagilim.put(p, 0);
        }
        // Puan dağılımı: 1-5 arası her puandan kaç yorum var
        jdbc.query("""
                SELECT y.puan, COUNT(*) AS adet
                FROM yorumlar y
                JOIN randevular r ON r.id = y.randevu_id
                JOIN sahalar s    ON s.id = r.saha_id
                WHERE s.isletme_id = ?
                GROUP BY y.puan
                """, rs -> {
                    dagilim.put(rs.getInt("puan"), rs.getInt("adet"));
                }, isletmeId);

        double ortalama = liste.stream().mapToInt(m -> ((Number) m.get("puan")).intValue()).average().orElse(0);
        Map<String, Object> cevap = new LinkedHashMap<>();
        cevap.put("ortalama", Math.round(ortalama * 100) / 100.0);
        cevap.put("adet", liste.size());
        cevap.put("dagilim", dagilim);
        cevap.put("yorumlar", liste);
        return cevap;
    }
}
