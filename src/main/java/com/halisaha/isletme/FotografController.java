package com.halisaha.isletme;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.OturumKullanici;

/**
 * İşletme fotoğrafları. Dosya diske kaydedilir, veritabanında sadece yolu tutulur
 * (örn. "uploads/isletme1/3f2a....jpg"). Tarayıcı "/" + dosya_yolu adresinden açar.
 * GET    /api/panel/isletmeler/{id}/fotograflar
 * POST   /api/panel/isletmeler/{id}/fotograflar   multipart, alan adı "dosya"
 * DELETE /api/panel/fotograflar/{fotoId}
 */
@RestController
@RequestMapping("/api/panel")
public class FotografController {

    private static final Logger log = LoggerFactory.getLogger(FotografController.class);
    private static final int EN_FAZLA_FOTOGRAF = 20;

    public record Fotograf(long id, String dosyaYolu, String adres, LocalDateTime olusturma) {
    }

    private final JdbcTemplate jdbc;
    private final IsletmeServisi isletmeler;
    private final Path kok;

    public FotografController(JdbcTemplate jdbc, IsletmeServisi isletmeler,
                              @Value("${halisaha.yukleme-klasoru}") String klasor) {
        this.jdbc = jdbc;
        this.isletmeler = isletmeler;
        this.kok = Paths.get(klasor).toAbsolutePath().normalize();
    }

    @GetMapping("/isletmeler/{isletmeId}/fotograflar")
    public List<Fotograf> listele(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        return jdbc.query("""
                SELECT id, dosya_yolu, olusturma FROM isletme_fotograflari
                WHERE isletme_id = ? ORDER BY id
                """,
                (rs, i) -> new Fotograf(rs.getLong("id"), rs.getString("dosya_yolu"),
                        "/" + rs.getString("dosya_yolu"), rs.getTimestamp("olusturma").toLocalDateTime()),
                isletmeId);
    }

    @PostMapping("/isletmeler/{isletmeId}/fotograflar")
    @ResponseStatus(HttpStatus.CREATED)
    public void yukle(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId,
                      @RequestParam("dosya") MultipartFile dosya) throws IOException {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        if (dosya.isEmpty()) {
            throw IsKuraliHatasi.gecersiz("Dosya seçilmedi.");
        }
        Integer adet = jdbc.queryForObject(
                "SELECT COUNT(*) FROM isletme_fotograflari WHERE isletme_id = ?", Integer.class, isletmeId);
        if (adet != null && adet >= EN_FAZLA_FOTOGRAF) {
            throw IsKuraliHatasi.cakisma("En fazla " + EN_FAZLA_FOTOGRAF + " fotoğraf yüklenebilir.");
        }

        String uzanti = resimTuru(dosya); // içeriğe bakarak: jpg, png ya da webp
        String klasorAdi = "isletme" + isletmeId;
        String dosyaAdi = UUID.randomUUID() + "." + uzanti;
        Path klasor = kok.resolve(klasorAdi);
        Files.createDirectories(klasor);
        Path hedef = klasor.resolve(dosyaAdi);
        try (InputStream in = dosya.getInputStream()) {
            Files.copy(in, hedef);
        }
        String dosyaYolu = "uploads/" + klasorAdi + "/" + dosyaAdi;
        try {
            jdbc.update("INSERT INTO isletme_fotograflari (isletme_id, dosya_yolu) VALUES (?, ?)", isletmeId, dosyaYolu);
        } catch (RuntimeException e) {
            Files.deleteIfExists(hedef);
            throw e;
        }
    }

    @DeleteMapping("/fotograflar/{fotoId}")
    public void sil(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long fotoId) {
        List<String> yol = jdbc.query("""
                SELECT f.dosya_yolu FROM isletme_fotograflari f
                JOIN isletmeler i ON i.id = f.isletme_id
                WHERE f.id = ? AND i.sahip_id = ?
                """, (rs, i) -> rs.getString(1), fotoId, ben.getId());
        if (yol.isEmpty()) {
            throw IsKuraliHatasi.bulunamadi("Fotoğraf bulunamadı.");
        }
        jdbc.update("DELETE FROM isletme_fotograflari WHERE id = ?", fotoId);
        dosyayiSil(yol.get(0));
    }

    private void dosyayiSil(String dosyaYolu) {
        if (!dosyaYolu.startsWith("uploads/")) {
            return;
        }
        Path dosya = kok.resolve(dosyaYolu.substring("uploads/".length())).normalize();
        if (!dosya.startsWith(kok)) {
            return; // klasör dışına çıkan yol, dokunma
        }
        try {
            Files.deleteIfExists(dosya);
        } catch (IOException e) {
            log.warn("Fotoğraf dosyası silinemedi: {}", dosya, e);
        }
    }

    /** Dosyanın ilk baytlarına bakarak gerçekten resim olup olmadığını anlar. */
    private static String resimTuru(MultipartFile dosya) throws IOException {
        byte[] b = new byte[12];
        int okunan;
        try (InputStream in = dosya.getInputStream()) {
            okunan = in.readNBytes(b, 0, b.length);
        }
        if (okunan >= 3 && (b[0] & 0xFF) == 0xFF && (b[1] & 0xFF) == 0xD8 && (b[2] & 0xFF) == 0xFF) {
            return "jpg";
        }
        if (okunan >= 8 && (b[0] & 0xFF) == 0x89 && b[1] == 'P' && b[2] == 'N' && b[3] == 'G') {
            return "png";
        }
        if (okunan >= 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P') {
            return "webp";
        }
        throw IsKuraliHatasi.gecersiz("Sadece JPG, PNG veya WEBP resim yüklenebilir.");
    }
}
