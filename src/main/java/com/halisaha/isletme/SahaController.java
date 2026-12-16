package com.halisaha.isletme;

import java.math.BigDecimal;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.OturumKullanici;
import com.halisaha.ortak.Saat;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/panel")
public class SahaController {

    public record Saha(long id, long isletmeId, String ad, BigDecimal fiyat, boolean aktif,
                       int gelecekRandevu, int toplamRandevu) {
    }

    public record SahaIstegi(
            @NotBlank(message = "Saha adı boş olamaz.") @Size(max = 100, message = "Saha adı en fazla 100 karakter.") String ad,
            @NotNull(message = "Fiyat boş olamaz.")
            @DecimalMin(value = "0.01", message = "Fiyat 0'dan büyük olmalı.")
            @DecimalMax(value = "99999999.99", message = "Fiyat çok büyük.") BigDecimal fiyat,
            Boolean aktif) {
    }

    private final JdbcTemplate jdbc;
    private final IsletmeServisi isletmeler;

    public SahaController(JdbcTemplate jdbc, IsletmeServisi isletmeler) {
        this.jdbc = jdbc;
        this.isletmeler = isletmeler;
    }

    @GetMapping("/isletmeler/{isletmeId}/sahalar")
    public List<Saha> listele(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        // Sahaları ileri tarihli ve toplam randevu sayısıyla listeler (randevusu olmayan saha da gelsin diye LEFT JOIN)
        return jdbc.query("""
                SELECT s.id, s.isletme_id, s.ad, s.fiyat, s.aktif,
                       COUNT(CASE WHEN r.durum = 'AKTIF' AND r.tarih >= ? THEN 1 END) AS gelecek,
                       COUNT(r.id) AS toplam
                FROM sahalar s
                LEFT JOIN randevular r ON r.saha_id = s.id
                WHERE s.isletme_id = ?
                GROUP BY s.id, s.isletme_id, s.ad, s.fiyat, s.aktif
                ORDER BY s.aktif DESC, s.ad
                """,
                (rs, i) -> new Saha(rs.getLong("id"), rs.getLong("isletme_id"), rs.getString("ad"),
                        rs.getBigDecimal("fiyat"), rs.getBoolean("aktif"), rs.getInt("gelecek"), rs.getInt("toplam")),
                Saat.bugun(), isletmeId);
    }

    @PostMapping("/isletmeler/{isletmeId}/sahalar")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public void ekle(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId,
                     @Valid @RequestBody SahaIstegi b) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        adTekrarKontrol(isletmeId, b.ad().trim(), 0);
        // Yeni saha ekler
        jdbc.update("INSERT INTO sahalar (isletme_id, ad, fiyat, aktif) VALUES (?, ?, ?, ?)",
                isletmeId, b.ad().trim(), b.fiyat(), b.aktif() == null || b.aktif());
    }

    @PutMapping("/sahalar/{sahaId}")
    @Transactional
    public void guncelle(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long sahaId,
                         @Valid @RequestBody SahaIstegi b) {
        long isletmeId = sahaninIsletmesi(sahaId, ben.getId());
        adTekrarKontrol(isletmeId, b.ad().trim(), sahaId);
        boolean aktif = b.aktif() == null || b.aktif();
        if (!aktif) {
            // Saha pasif yapılmadan önce ileri tarihli aktif randevusu var mı diye sayar
            Integer gelecek = jdbc.queryForObject("""
                    SELECT COUNT(*) FROM randevular
                    WHERE saha_id = ? AND durum = 'AKTIF' AND tarih >= ?
                    """, Integer.class, sahaId, Saat.bugun());
            if (gelecek != null && gelecek > 0) {
                throw IsKuraliHatasi.cakisma("Bu sahada " + gelecek
                        + " ileri tarihli aktif randevu var. Pasif yapmadan önce bu randevuları iptal edin.");
            }
        }
        // Sahanın adını, fiyatını ve aktifliğini günceller
        jdbc.update("UPDATE sahalar SET ad = ?, fiyat = ?, aktif = ? WHERE id = ?",
                b.ad().trim(), b.fiyat(), aktif, sahaId);
    }

    @DeleteMapping("/sahalar/{sahaId}")
    @Transactional
    public void sil(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long sahaId) {
        sahaninIsletmesi(sahaId, ben.getId());
        // Sahanın hiç randevusu var mı (varsa silinmez, randevu geçmişi kaybolmasın)
        Integer randevu = jdbc.queryForObject("SELECT COUNT(*) FROM randevular WHERE saha_id = ?", Integer.class, sahaId);
        if (randevu != null && randevu > 0) {
            throw IsKuraliHatasi.cakisma("Bu sahanın randevu geçmişi var, silinemez. Bunun yerine pasif yapabilirsiniz.");
        }
        // Randevusu olmayan sahayı siler
        jdbc.update("DELETE FROM sahalar WHERE id = ?", sahaId);
    }

    private long sahaninIsletmesi(long sahaId, long sahipId) {
        // Saha bu kullanıcının işletmesine mi ait, kontrol edip işletme id'sini döner
        List<Long> id = jdbc.query("""
                SELECT s.isletme_id FROM sahalar s
                JOIN isletmeler i ON i.id = s.isletme_id
                WHERE s.id = ? AND i.sahip_id = ?
                """, (rs, i) -> rs.getLong(1), sahaId, sahipId);
        if (id.isEmpty()) {
            throw IsKuraliHatasi.bulunamadi("Saha bulunamadı.");
        }
        return id.get(0);
    }

    private void adTekrarKontrol(long isletmeId, String ad, long haricSahaId) {
        // Aynı işletmede aynı adda başka saha var mı (düzenlenen sahanın kendisi hariç)
        Integer adet = jdbc.queryForObject(
                "SELECT COUNT(*) FROM sahalar WHERE isletme_id = ? AND ad = ? AND id <> ?",
                Integer.class, isletmeId, ad, haricSahaId);
        if (adet != null && adet > 0) {
            throw IsKuraliHatasi.cakisma("Bu işletmede aynı adda bir saha zaten var.");
        }
    }
}
