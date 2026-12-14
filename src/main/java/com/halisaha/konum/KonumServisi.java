package com.halisaha.konum;

import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.halisaha.ortak.IsKuraliHatasi;

/**
 * İller hazır gelir (baslangic_verisi.sql). İlçe ve mahalleyi işletme sahibi yazar:
 * yazılan ad o ilde / ilçede zaten varsa mevcut kayıt kullanılır, yoksa yeni satır eklenir.
 *
 * Karşılaştırma tablonun utf8mb4_turkish_ci karşılaştırmasıyla yapılır, yani büyük-küçük harf
 * farkı gözetilmez ("kadıköy" = "Kadıköy"). Adlar kaydedilmeden önce düzenlenir
 * (fazla boşluklar silinir, her kelimenin ilk harfi büyük yapılır).
 */
@Service
public class KonumServisi {

    private static final Locale TR = Locale.forLanguageTag("tr");

    private final JdbcTemplate jdbc;

    public KonumServisi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** İl + ilçe adı + mahalle adı -> mahalle id (gerekirse ilçe ve mahalleyi ekler). */
    @Transactional(propagation = Propagation.MANDATORY)
    public int mahalleBulVeyaEkle(int ilId, String ilceAdi, String mahalleAdi) {
        String ilce = adDuzenle(ilceAdi, 100, "İlçe");
        String mahalle = adDuzenle(mahalleAdi, 150, "Mahalle");

        // İl satırını kilitle: aynı ilde aynı anda iki başvuru aynı yeni ilçeyi iki kez ekleyemesin.
        List<Integer> il = jdbc.query("SELECT id FROM iller WHERE id = ? FOR UPDATE", (rs, i) -> rs.getInt(1), ilId);
        if (il.isEmpty()) {
            throw IsKuraliHatasi.gecersiz("Seçilen il bulunamadı.");
        }

        int ilceId = bulVeyaEkle(
                "SELECT id FROM ilceler WHERE il_id = ? AND ad = ? ORDER BY id LIMIT 1",
                "INSERT INTO ilceler (il_id, ad) VALUES (?, ?)", ilId, ilce);
        return bulVeyaEkle(
                "SELECT id FROM mahalleler WHERE ilce_id = ? AND ad = ? ORDER BY id LIMIT 1",
                "INSERT INTO mahalleler (ilce_id, ad) VALUES (?, ?)", ilceId, mahalle);
    }

    private int bulVeyaEkle(String bulSql, String ekleSql, int ustId, String ad) {
        List<Integer> var = jdbc.query(bulSql, (rs, i) -> rs.getInt(1), ustId, ad);
        if (!var.isEmpty()) {
            return var.get(0);
        }
        jdbc.update(ekleSql, ustId, ad);
        return jdbc.queryForObject("SELECT LAST_INSERT_ID()", Integer.class);
    }

    /** "  kadıköy   merkez " -> "Kadıköy Merkez" */
    static String adDuzenle(String ad, int enFazla, String alan) {
        String temiz = ad == null ? "" : ad.strip().replaceAll("\\s+", " ");
        if (temiz.isEmpty()) {
            throw IsKuraliHatasi.gecersiz(alan + " boş olamaz.");
        }
        if (temiz.length() > enFazla) {
            throw IsKuraliHatasi.gecersiz(alan + " en fazla " + enFazla + " karakter olabilir.");
        }
        StringBuilder sonuc = new StringBuilder();
        for (String kelime : temiz.split(" ")) {
            if (!sonuc.isEmpty()) {
                sonuc.append(' ');
            }
            String kucuk = kelime.toLowerCase(TR);
            sonuc.append(kucuk.substring(0, 1).toUpperCase(TR)).append(kucuk.substring(1));
        }
        return sonuc.toString();
    }
}
