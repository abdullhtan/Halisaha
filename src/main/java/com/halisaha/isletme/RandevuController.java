package com.halisaha.isletme;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.BlokHesaplayici;
import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.OturumKullanici;
import com.halisaha.ortak.Saat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * İşletmeye gelen randevular.
 * GET  /api/panel/isletmeler/{id}/takvim?tarih=2026-12-12         günlük tablo: sahalar x saat blokları
 * GET  /api/panel/isletmeler/{id}/randevular?baslangic=&bitis=&sahaId=&durum=   liste
 * POST /api/panel/randevular/{randevuId}/iptal  {sebep}              işletme iptali
 */
@RestController
@RequestMapping("/api/panel")
public class RandevuController {

    public record Randevu(long id, long sahaId, String sahaAd, long kullaniciId, String kullaniciAd,
                          String kullaniciTelefon, String kullaniciEposta, LocalDate tarih,
                          String baslangic, String bitis, String durum, String iptalSebebi,
                          LocalDateTime olusturma, BigDecimal fiyat, Integer puan, boolean gelecekte) {
    }

    public record Hucre(String baslangic, String bitis, boolean gecmis, Randevu randevu) {
    }

    public record TakvimSahasi(long id, String ad, BigDecimal fiyat, boolean aktif, List<Hucre> hucreler) {
    }

    public record IptalIstegi(
            @NotBlank(message = "İptal sebebi yazılmalı.") @Size(max = 255, message = "Sebep en fazla 255 karakter.") String sebep) {
    }

    private static final Set<String> DURUMLAR = Set.of("AKTIF", "KULLANICI_IPTAL", "ISLETME_IPTAL");

    private static final String RANDEVU_SECIM = """
            SELECT r.id, r.saha_id, s.ad AS saha_ad, r.kullanici_id, k.ad_soyad, k.telefon, k.eposta,
                   r.tarih, r.baslangic, r.bitis, r.durum, r.iptal_sebebi, r.olusturma, s.fiyat, y.puan
            FROM randevular r
            JOIN sahalar s      ON s.id = r.saha_id
            JOIN kullanicilar k ON k.id = r.kullanici_id
            LEFT JOIN yorumlar y ON y.randevu_id = r.id
            """;

    private final JdbcTemplate jdbc;
    private final IsletmeServisi isletmeler;

    public RandevuController(JdbcTemplate jdbc, IsletmeServisi isletmeler) {
        this.jdbc = jdbc;
        this.isletmeler = isletmeler;
    }

    @GetMapping("/isletmeler/{isletmeId}/takvim")
    public Map<String, Object> takvim(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId,
                                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate tarih) {
        Isletme isletme = isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        LocalDate gun = tarih != null ? tarih : Saat.bugun();

        var bloklar = BlokHesaplayici.bloklar(isletme.acilisDakika(), isletme.kapanisDakika(), isletme.blokDakika());

        List<Randevu> randevular = jdbc.query(RANDEVU_SECIM + """
                WHERE s.isletme_id = ? AND r.tarih = ? AND r.durum = 'AKTIF'
                ORDER BY r.baslangic
                """, RandevuController::satir, isletmeId, gun);

        // Aktif sahalar + o gün randevusu olan pasif sahalar
        Set<Long> randevuluSahalar = new HashSet<>();
        randevular.forEach(r -> randevuluSahalar.add(r.sahaId()));

        record SahaSatiri(long id, String ad, BigDecimal fiyat, boolean aktif) {
        }
        List<SahaSatiri> sahalar = jdbc.query(
                "SELECT id, ad, fiyat, aktif FROM sahalar WHERE isletme_id = ? ORDER BY ad",
                (rs, i) -> new SahaSatiri(rs.getLong("id"), rs.getString("ad"), rs.getBigDecimal("fiyat"), rs.getBoolean("aktif")),
                isletmeId);

        List<Randevu> yerlesmeyen = new ArrayList<>(randevular);
        List<TakvimSahasi> tablo = new ArrayList<>();
        for (SahaSatiri s : sahalar) {
            if (!s.aktif() && !randevuluSahalar.contains(s.id())) {
                continue;
            }
            List<Hucre> hucreler = new ArrayList<>();
            for (var b : bloklar) {
                Randevu bulunan = randevular.stream()
                        .filter(r -> r.sahaId() == s.id() && Saat.dakika(r.baslangic()) == b.baslangic())
                        .findFirst().orElse(null);
                if (bulunan != null) {
                    yerlesmeyen.remove(bulunan);
                }
                boolean gecmis = !Saat.gelecekteMi(gun, b.baslangic());
                hucreler.add(new Hucre(b.baslangicMetin(), b.bitisMetin(), gecmis, bulunan));
            }
            tablo.add(new TakvimSahasi(s.id(), s.ad(), s.fiyat(), s.aktif(), hucreler));
        }

        Map<String, Object> cevap = new LinkedHashMap<>();
        cevap.put("tarih", gun);
        cevap.put("acilisSaati", isletme.acilisSaati());
        cevap.put("kapanisSaati", isletme.kapanisSaati());
        cevap.put("blokDakika", isletme.blokDakika());
        cevap.put("bloklar", bloklar.stream().map(b -> Map.of("baslangic", b.baslangicMetin(), "bitis", b.bitisMetin())).toList());
        cevap.put("sahalar", tablo);
        // Eski blok ayarlarıyla alınmış ve bugünkü bloklara oturmayan randevular (normalde boş olur)
        cevap.put("bloklaraUymayan", yerlesmeyen);
        return cevap;
    }

    @GetMapping("/isletmeler/{isletmeId}/randevular")
    public List<Randevu> listele(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate baslangic,
                                 @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bitis,
                                 @RequestParam(required = false) Long sahaId,
                                 @RequestParam(required = false) String durum) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        LocalDate bas = baslangic != null ? baslangic : Saat.bugun();
        LocalDate son = bitis != null ? bitis : bas.plusDays(30);
        if (son.isBefore(bas)) {
            throw IsKuraliHatasi.gecersiz("Bitiş tarihi başlangıçtan önce olamaz.");
        }
        if (ChronoUnit.DAYS.between(bas, son) > 366) {
            throw IsKuraliHatasi.gecersiz("En fazla 1 yıllık aralık seçilebilir.");
        }

        StringBuilder sql = new StringBuilder(RANDEVU_SECIM)
                .append(" WHERE s.isletme_id = ? AND r.tarih BETWEEN ? AND ?");
        List<Object> parametreler = new ArrayList<>(List.of(isletmeId, bas, son));
        if (sahaId != null) {
            sql.append(" AND r.saha_id = ?");
            parametreler.add(sahaId);
        }
        if (durum != null && !durum.isBlank()) {
            if (!DURUMLAR.contains(durum)) {
                throw IsKuraliHatasi.gecersiz("Geçersiz durum.");
            }
            sql.append(" AND r.durum = ?");
            parametreler.add(durum);
        }
        sql.append(" ORDER BY r.tarih, r.baslangic, s.ad LIMIT 1000");
        return jdbc.query(sql.toString(), RandevuController::satir, parametreler.toArray());
    }

    /**
     * İşletme iptali. aktif_anahtar NULL yapılınca aynı saat tekrar alınabilir hale gelir
     * (UNIQUE(saha_id, tarih, baslangic, aktif_anahtar) kısıtı NULL'ları eşit saymaz).
     */
    @PostMapping("/randevular/{randevuId}/iptal")
    @Transactional
    public Randevu iptalEt(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long randevuId,
                           @Valid @RequestBody IptalIstegi istek) {
        Randevu r = jdbc.query(RANDEVU_SECIM + """
                JOIN isletmeler i ON i.id = s.isletme_id
                WHERE r.id = ? AND i.sahip_id = ?
                """, RandevuController::satir, randevuId, ben.getId())
                .stream().findFirst()
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("Randevu bulunamadı."));

        if (!"AKTIF".equals(r.durum())) {
            throw IsKuraliHatasi.cakisma("Bu randevu zaten iptal edilmiş.");
        }
        if (!r.gelecekte()) {
            throw IsKuraliHatasi.cakisma("Başlamış ya da geçmiş bir randevu iptal edilemez.");
        }
        int guncellenen = jdbc.update("""
                UPDATE randevular
                SET durum = 'ISLETME_IPTAL', iptal_sebebi = ?, aktif_anahtar = NULL
                WHERE id = ? AND durum = 'AKTIF'
                """, istek.sebep().trim(), randevuId);
        if (guncellenen == 0) {
            throw IsKuraliHatasi.cakisma("Randevu bu sırada değişti, sayfayı yenileyin.");
        }
        return jdbc.query(RANDEVU_SECIM + " WHERE r.id = ?", RandevuController::satir, randevuId).get(0);
    }

    static Randevu satir(ResultSet rs, int i) throws SQLException {
        LocalDate tarih = rs.getObject("tarih", LocalDate.class);
        int bas = Saat.dakika(rs.getString("baslangic"));
        int puanDeger = rs.getInt("puan");
        Integer puan = rs.wasNull() ? null : puanDeger;
        return new Randevu(
                rs.getLong("id"), rs.getLong("saha_id"), rs.getString("saha_ad"),
                rs.getLong("kullanici_id"), rs.getString("ad_soyad"), rs.getString("telefon"), rs.getString("eposta"),
                tarih, Saat.metin(bas), Saat.metin(Saat.dakika(rs.getString("bitis"))),
                rs.getString("durum"), rs.getString("iptal_sebebi"),
                rs.getTimestamp("olusturma").toLocalDateTime(), rs.getBigDecimal("fiyat"),
                puan,
                Saat.gelecekteMi(tarih, bas));
    }
}
