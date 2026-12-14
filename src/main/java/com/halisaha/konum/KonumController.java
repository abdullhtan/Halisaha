package com.halisaha.konum;

import java.util.List;
import java.util.Map;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * İl -> ilçe -> mahalle açılır listeleri için (herkese açık).
 * GET /api/konum/iller
 * GET /api/konum/iller/{ilId}/ilceler
 * GET /api/konum/ilceler/{ilceId}/mahalleler
 * GET /api/konum/mahalleler/{mahalleId}   seçili mahallenin ilçe ve il bilgisi (formu doldurmak için)
 */
@RestController
@RequestMapping("/api/konum")
public class KonumController {

    private final JdbcTemplate jdbc;

    public KonumController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public record Secenek(int id, String ad) {
    }

    @GetMapping("/iller")
    public List<Secenek> iller() {
        return jdbc.query("SELECT id, ad FROM iller ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")));
    }

    @GetMapping("/iller/{ilId}/ilceler")
    public List<Secenek> ilceler(@PathVariable int ilId) {
        return jdbc.query("SELECT id, ad FROM ilceler WHERE il_id = ? ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")), ilId);
    }

    @GetMapping("/ilceler/{ilceId}/mahalleler")
    public List<Secenek> mahalleler(@PathVariable int ilceId) {
        return jdbc.query("SELECT id, ad FROM mahalleler WHERE ilce_id = ? ORDER BY ad",
                (rs, i) -> new Secenek(rs.getInt("id"), rs.getString("ad")), ilceId);
    }

    @GetMapping("/mahalleler/{mahalleId}")
    public Map<String, Object> mahalle(@PathVariable int mahalleId) {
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
