package com.halisaha.kullanici;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.BlokHesaplayici;
import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.OturumKullanici;
import com.halisaha.ortak.Saat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Kullanıcının randevuları ve yorumları (sadece rol = KULLANICI).
 * POST /api/kullanici/randevular               {sahaId, tarih, baslangic}   randevu al
 * GET  /api/kullanici/randevular               benim randevularım
 * POST /api/kullanici/randevular/{id}/iptal    kullanıcı iptali (başlangıçtan en geç 3 saat önce)
 * POST /api/kullanici/randevular/{id}/yorum    {puan, yorum}  (randevu bittikten sonra, bir kez)
 */
@RestController
@RequestMapping("/api/kullanici")
public class KullaniciRandevuController {

    /** Randevu başlangıcına bu kadar saatten az kaldıysa kullanıcı iptal edemez. */
    public static final int IPTAL_SON_SAAT = 3;

    public record RandevuIstegi(
            @NotNull(message = "Saha seçilmeli.") Long sahaId,
            @NotNull(message = "Tarih seçilmeli.") LocalDate tarih,
            @NotBlank(message = "Saat seçilmeli.") String baslangic) {
    }

    public record YorumIstegi(
            @NotNull(message = "Puan verilmeli.") @Min(value = 1, message = "Puan 1-5 arası olmalı.")
            @Max(value = 5, message = "Puan 1-5 arası olmalı.") Integer puan,
            @Size(max = 1000, message = "Yorum en fazla 1000 karakter.") String yorum) {
    }

    public record Randevu(long id, long isletmeId, String isletmeAd, String isletmeTelefon, String adres,
                          String sahaAd, BigDecimal fiyat, LocalDate tarih, String baslangic, String bitis,
                          String durum, String iptalSebebi, LocalDateTime olusturma,
                          Integer puan, String yorum,
                          boolean gelecekte, boolean iptalEdilebilir, boolean yorumYapilabilir) {
    }

    private static final String RANDEVU_SECIM = """
            SELECT r.id, i.id AS isletme_id, i.ad AS isletme_ad, i.telefon AS isletme_telefon,
                   CONCAT_WS(', ', i.adres, m.ad, ilce.ad, il.ad) AS adres,
                   s.ad AS saha_ad, s.fiyat, r.tarih, r.baslangic, r.bitis, r.durum, r.iptal_sebebi,
                   r.olusturma, y.puan, y.yorum
            FROM randevular r
            JOIN sahalar s    ON s.id = r.saha_id
            JOIN isletmeler i ON i.id = s.isletme_id
            JOIN mahalleler m ON m.id = i.mahalle_id
            JOIN ilceler ilce ON ilce.id = m.ilce_id
            JOIN iller il     ON il.id = ilce.il_id
            LEFT JOIN yorumlar y ON y.randevu_id = r.id
            """;

    private final JdbcTemplate jdbc;
    private final KesifController kesif;

    public KullaniciRandevuController(JdbcTemplate jdbc, KesifController kesif) {
        this.jdbc = jdbc;
        this.kesif = kesif;
    }

    /**
     * Randevu alma. Kontroller:
     *  1) saha aktif ve işletmesi onaylı,
     *  2) tarih bugün ile 30 gün sonrası arasında, saat henüz geçmemiş,
     *  3) saat işletmenin bloklarından biri (BlokHesaplayici.gecerliBlokMu),
     *  4) o sahada bu aralıkla çakışan aktif randevu yok.
     * Saha satırı FOR UPDATE ile kilitlenir: aynı sahaya aynı anda gelen iki istek sırayla işlenir.
     * Yine de çakışma olursa UNIQUE(saha_id, tarih, baslangic, aktif_anahtar) kısıtı engeller.
     */
    @PostMapping("/randevular")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public Randevu randevuAl(@AuthenticationPrincipal OturumKullanici ben, @Valid @RequestBody RandevuIstegi istek) {
        record SahaBilgi(long isletmeId, boolean aktif) {
        }
        SahaBilgi saha = jdbc.query("SELECT isletme_id, aktif FROM sahalar WHERE id = ? FOR UPDATE",
                        (rs, n) -> new SahaBilgi(rs.getLong("isletme_id"), rs.getBoolean("aktif")), istek.sahaId())
                .stream().findFirst()
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("Saha bulunamadı."));
        if (!saha.aktif()) {
            throw IsKuraliHatasi.gecersiz("Bu saha şu anda randevuya kapalı.");
        }
        var isletme = kesif.onayliIsletme(saha.isletmeId());

        KesifController.tarihKontrol(istek.tarih());
        int bas = Saat.dakika(istek.baslangic());
        int bit = bas + isletme.blokDakika();
        if (!BlokHesaplayici.gecerliBlokMu(isletme.acilisDakika(), isletme.kapanisDakika(), isletme.blokDakika(), bas, bit)) {
            throw IsKuraliHatasi.gecersiz("Seçilen saat bu işletmenin randevu saatlerinden biri değil.");
        }
        if (!Saat.gelecekteMi(istek.tarih(), bas)) {
            throw IsKuraliHatasi.gecersiz("Bu saat geçti, başka bir saat seçin.");
        }

        Integer cakisan = jdbc.queryForObject("""
                SELECT COUNT(*) FROM randevular
                WHERE saha_id = ? AND tarih = ? AND durum = 'AKTIF'
                  AND baslangic < ? AND bitis > ?
                """, Integer.class, istek.sahaId(), istek.tarih(), Saat.sql(bit), Saat.sql(bas));
        if (cakisan != null && cakisan > 0) {
            throw IsKuraliHatasi.cakisma("Bu saat dolu, başka bir saat seçin.");
        }

        var anahtar = new GeneratedKeyHolder();
        try {
            jdbc.update(con -> {
                var ps = con.prepareStatement("""
                        INSERT INTO randevular (saha_id, kullanici_id, tarih, baslangic, bitis, durum, aktif_anahtar)
                        VALUES (?, ?, ?, ?, ?, 'AKTIF', 1)
                        """, new String[] {"id"});
                ps.setLong(1, istek.sahaId());
                ps.setLong(2, ben.getId());
                ps.setObject(3, istek.tarih());
                ps.setString(4, Saat.sql(bas));
                ps.setString(5, Saat.sql(bit));
                return ps;
            }, anahtar);
        } catch (DuplicateKeyException e) {
            throw IsKuraliHatasi.cakisma("Bu saat az önce doldu, başka bir saat seçin.");
        }
        return getir(anahtar.getKey().longValue(), ben.getId());
    }

    @GetMapping("/randevular")
    public List<Randevu> randevularim(@AuthenticationPrincipal OturumKullanici ben) {
        return jdbc.query(RANDEVU_SECIM + """
                WHERE r.kullanici_id = ?
                ORDER BY r.tarih DESC, r.baslangic DESC
                LIMIT 500
                """, KullaniciRandevuController::satir, ben.getId());
    }

    /**
     * Kullanıcı iptali. aktif_anahtar NULL yapılır ki aynı saat başkası tarafından tekrar alınabilsin
     * (UNIQUE kısıtı NULL değerleri birbirine eşit saymaz).
     */
    @PostMapping("/randevular/{id}/iptal")
    @Transactional
    public Randevu iptalEt(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long id) {
        Randevu r = getir(id, ben.getId());
        if (!"AKTIF".equals(r.durum())) {
            throw IsKuraliHatasi.cakisma("Bu randevu zaten iptal edilmiş.");
        }
        if (!r.iptalEdilebilir()) {
            throw IsKuraliHatasi.cakisma("Randevuya " + IPTAL_SON_SAAT + " saatten az kaldığı için iptal edilemez.");
        }
        int guncellenen = jdbc.update("""
                UPDATE randevular
                SET durum = 'KULLANICI_IPTAL', aktif_anahtar = NULL
                WHERE id = ? AND kullanici_id = ? AND durum = 'AKTIF'
                """, id, ben.getId());
        if (guncellenen == 0) {
            throw IsKuraliHatasi.cakisma("Randevu bu sırada değişti, sayfayı yenileyin.");
        }
        return getir(id, ben.getId());
    }

    @PostMapping("/randevular/{id}/yorum")
    @ResponseStatus(HttpStatus.CREATED)
    public Randevu yorumYap(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long id,
                            @Valid @RequestBody YorumIstegi istek) {
        Randevu r = getir(id, ben.getId());
        if (r.puan() != null) {
            throw IsKuraliHatasi.cakisma("Bu randevu için zaten yorum yaptınız.");
        }
        if (!r.yorumYapilabilir()) {
            throw IsKuraliHatasi.gecersiz("Sadece oynanmış (bitmiş ve iptal edilmemiş) randevulara yorum yapılabilir.");
        }
        String metin = istek.yorum() == null || istek.yorum().isBlank() ? null : istek.yorum().strip();
        try {
            jdbc.update("INSERT INTO yorumlar (randevu_id, puan, yorum) VALUES (?, ?, ?)", id, istek.puan(), metin);
        } catch (DuplicateKeyException e) {
            throw IsKuraliHatasi.cakisma("Bu randevu için zaten yorum yaptınız.");
        }
        return getir(id, ben.getId());
    }

    private Randevu getir(long id, long kullaniciId) {
        return jdbc.query(RANDEVU_SECIM + " WHERE r.id = ? AND r.kullanici_id = ?",
                        KullaniciRandevuController::satir, id, kullaniciId)
                .stream().findFirst()
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("Randevu bulunamadı."));
    }

    static Randevu satir(ResultSet rs, int n) throws SQLException {
        LocalDate tarih = rs.getObject("tarih", LocalDate.class);
        int bas = Saat.dakika(rs.getString("baslangic"));
        int bit = Saat.dakika(rs.getString("bitis"));
        String durum = rs.getString("durum");
        int puanDeger = rs.getInt("puan");
        Integer puan = rs.wasNull() ? null : puanDeger;

        // 24:00 bitişi de doğru hesaplansın diye gün başına dakika ekleniyor (LocalTime kullanılmıyor).
        LocalDateTime baslangicZamani = tarih.atStartOfDay().plusMinutes(bas);
        LocalDateTime bitisZamani = tarih.atStartOfDay().plusMinutes(bit);
        LocalDateTime simdi = LocalDateTime.now(Saat.BOLGE);
        boolean aktif = "AKTIF".equals(durum);

        return new Randevu(
                rs.getLong("id"), rs.getLong("isletme_id"), rs.getString("isletme_ad"),
                rs.getString("isletme_telefon"), rs.getString("adres"),
                rs.getString("saha_ad"), rs.getBigDecimal("fiyat"),
                tarih, Saat.metin(bas), Saat.metin(bit), durum, rs.getString("iptal_sebebi"),
                rs.getTimestamp("olusturma").toLocalDateTime(),
                puan, rs.getString("yorum"),
                baslangicZamani.isAfter(simdi),
                aktif && baslangicZamani.isAfter(simdi.plusHours(IPTAL_SON_SAAT)),
                aktif && puan == null && !bitisZamani.isAfter(simdi));
    }
}
