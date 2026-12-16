package com.halisaha.konum;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/konum")
public class KonumController {

    private final JdbcTemplate jdbc;
    private final KonumServisi servis;

    public KonumController(JdbcTemplate jdbc, KonumServisi servis) {
        this.jdbc = jdbc;
        this.servis = servis;
    }

    @GetMapping("/eslestir")
    public KonumServisi.Eslesme eslestir(@RequestParam int ilId,
            @RequestParam(defaultValue = "") List<String> ilce,
            @RequestParam(defaultValue = "") List<String> mahalle) {
        return servis.eslestir(ilId, ilce.stream().limit(8).toList(), mahalle.stream().limit(8).toList());
    }

    public record Secenek(int id, String ad) {
    }

    @GetMapping("/iller")
    public List<Secenek> iller() {
        // İl listesi
        return jdbc.query("SELECT id, ad FROM iller ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")));
    }

    @GetMapping("/iller/{ilId}/ilceler")
    public List<Secenek> ilceler(@PathVariable int ilId) {
        // Seçilen ilin ilçeleri
        return jdbc.query("SELECT id, ad FROM ilceler WHERE il_id = ? ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")), ilId);
    }

    @GetMapping("/ilceler/{ilceId}/mahalleler")
    public List<Secenek> mahalleler(@PathVariable int ilceId) {
        // Seçilen ilçenin mahalleleri
        return jdbc.query("SELECT id, ad FROM mahalleler WHERE ilce_id = ? ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")), ilceId);
    }

    @GetMapping("/mahalleler/{mahalleId}")
    public Map<String, Object> mahalle(@PathVariable int mahalleId) {
        // Mahallenin ilçe ve il bilgisi
        return jdbc.queryForMap("""
                SELECT m.id AS mahalleId, m.ad AS mahalle,
                       ilce.id AS ilceId, ilce.ad AS ilce,
                       il.id AS ilId, il.ad AS il
                FROM mahalleler m
                JOIN ilceler ilce ON ilce.id = m.ilce_id
                JOIN iller il     ON il.id = ilce.il_id
                WHERE m.id = ?
                """, mahalleId);
    }
}
