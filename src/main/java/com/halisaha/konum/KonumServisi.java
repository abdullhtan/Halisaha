package com.halisaha.konum;

import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

/**
 * Haritada tıklanan noktanın adresini (OpenStreetMap'ten gelen adlar) veritabanındaki
 * il / ilçe / mahalle kayıtlarıyla eşleştirir. Adlar iki kaynakta farklı yazılabildiği için
 * karşılaştırmadan önce sadeleştirilir: "Caferağa Mahallesi" = "Caferağa Mah." = "caferağa".
 */
@Service
public class KonumServisi {

    private static final Locale TR = Locale.forLanguageTag("tr");

    private final JdbcTemplate jdbc;

    public KonumServisi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    /** Bulunamayan alanlar null döner (örn. il ve ilçe bulundu, mahalle bulunamadı). */
    public record Eslesme(Integer ilId, Integer ilceId, Integer mahalleId) {
    }

    private record Kayit(int id, String ad) {
    }

    /**
     * @param ilId          il plaka kodu (OpenStreetMap "TR-34" kodundan gelir)
     * @param ilceAdaylari  ilçe olabilecek adlar, öncelik sırasıyla (town, county, district ...)
     * @param mahalleAdaylari mahalle olabilecek adlar, öncelik sırasıyla (suburb, neighbourhood, village ...)
     */
    public Eslesme eslestir(int ilId, List<String> ilceAdaylari, List<String> mahalleAdaylari) {
        List<Kayit> il = jdbc.query("SELECT id, ad FROM iller WHERE id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilId);
        if (il.isEmpty()) {
            return new Eslesme(null, null, null);
        }
        List<Kayit> ilceler = jdbc.query("SELECT id, ad FROM ilceler WHERE il_id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilId);
        Kayit ilce = bul(ilceler, ilceAdaylari);
        if (ilce == null) {
            // İl merkezlerinde OpenStreetMap ilçe olarak "Ağrı" ya da "Ağrı Merkez" verir, listede ise "Merkez" geçer.
            String ilSade = sade(il.get(0).ad());
            boolean merkezMi = ilceAdaylari.stream().map(KonumServisi::sade)
                    .anyMatch(a -> a.equals(ilSade) || a.equals(ilSade + "merkez"));
            if (merkezMi) {
                ilce = ilceler.stream().filter(k -> sade(k.ad()).equals("merkez")).findFirst().orElse(null);
            }
        }
        if (ilce == null) {
            return new Eslesme(ilId, null, null);
        }
        List<Kayit> mahalleler = jdbc.query("SELECT id, ad FROM mahalleler WHERE ilce_id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilce.id());
        Kayit mahalle = bul(mahalleler, mahalleAdaylari);
        if (mahalle == null) {
            // OpenStreetMap bazen mahalleyi ilçe alanlarına koyar ("town": "Yavuz Mahallesi")
            mahalle = bul(mahalleler, ilceAdaylari);
        }
        return new Eslesme(ilId, ilce.id(), mahalle == null ? null : mahalle.id());
    }

    /** Adayları sırayla dener: önce tam eşleşme, sonra parantez öncesi kısmın eşleşmesi. */
    private static Kayit bul(List<Kayit> kayitlar, List<String> adaylar) {
        for (String aday : adaylar) {
            String a = sade(aday);
            if (a.isEmpty()) {
                continue;
            }
            for (Kayit k : kayitlar) {
                if (sade(k.ad()).equals(a)) {
                    return k;
                }
            }
            for (Kayit k : kayitlar) {
                if (sade(parantezsiz(k.ad())).equals(a)) {
                    return k;
                }
            }
        }
        return null;
    }

    private static String parantezsiz(String ad) {
        int i = ad.indexOf('(');
        return i < 0 ? ad : ad.substring(0, i);
    }

    /** "Caferağa Mahallesi" -> "caferağa", "Akdurak Köyü" -> "akdurak", "19 Mayıs Mah." -> "19mayıs" */
    static String sade(String ad) {
        if (ad == null) {
            return "";
        }
        // (?U): \b Türkçe harfleri de harf saysın ("Yeniçköy" içindeki "köy" silinmesin)
        return ad.toLowerCase(TR)
                .replaceAll("(?U)\\b(mahallesi|mahalle|mah\\.?|köyü|köy|beldesi)(?=\\s|$|\\))", " ")
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
