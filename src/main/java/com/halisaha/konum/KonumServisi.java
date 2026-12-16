package com.halisaha.konum;

import java.util.List;
import java.util.Locale;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

@Service
public class KonumServisi {

    private static final Locale TR = Locale.forLanguageTag("tr");

    private final JdbcTemplate jdbc;

    public KonumServisi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Eslesme(Integer ilId, Integer ilceId, Integer mahalleId) {
    }

    private record Kayit(int id, String ad) {
    }

    public Eslesme eslestir(int ilId, List<String> ilceAdaylari, List<String> mahalleAdaylari) {
        // Haritadan seçilen konumun ilini bulur
        List<Kayit> il = jdbc.query("SELECT id, ad FROM iller WHERE id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilId);
        if (il.isEmpty()) {
            return new Eslesme(null, null, null);
        }
        // O ilin ilçeleri (adla eşleştirmek için)
        List<Kayit> ilceler = jdbc.query("SELECT id, ad FROM ilceler WHERE il_id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilId);
        Kayit ilce = bul(ilceler, ilceAdaylari);
        if (ilce == null) {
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
        // O ilçenin mahalleleri
        List<Kayit> mahalleler = jdbc.query("SELECT id, ad FROM mahalleler WHERE ilce_id = ?",
                (rs, i) -> new Kayit(rs.getInt(1), rs.getString(2)), ilce.id());
        Kayit mahalle = bul(mahalleler, mahalleAdaylari);
        if (mahalle == null) {
            mahalle = bul(mahalleler, ilceAdaylari);
        }
        return new Eslesme(ilId, ilce.id(), mahalle == null ? null : mahalle.id());
    }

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

    static String sade(String ad) {
        if (ad == null) {
            return "";
        }
        return ad.toLowerCase(TR)
                .replaceAll("(?U)\\b(mahallesi|mahalle|mah\\.?|köyü|köy|beldesi)(?=\\s|$|\\))", " ")
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
