package com.halisaha.kullanici;

import java.util.List;
import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.OturumKullanici;
import com.halisaha.sohbet.SohbetServisi;

/**
 * Kullanıcının işletmelerle sohbeti (sadece rol = KULLANICI). Asıl iş SohbetServisi'nde,
 * işletme paneli de aynı servisi kullanıyor.
 * POST /api/kullanici/isletmeler/{isletmeId}/sohbet       sohbeti bul ya da aç -> {sohbetId}
 * GET  /api/kullanici/sohbetler                           sohbet listesi
 * GET  /api/kullanici/sohbetler/{id}/mesajlar?sonId=0     mesajlar
 * POST /api/kullanici/sohbetler/{id}/mesajlar  {icerik}   mesaj gönder
 * GET  /api/kullanici/okunmamis                           üst menüdeki rozet için
 */
@RestController
@RequestMapping("/api/kullanici")
public class KullaniciSohbetController {

    public record MesajIstegi(String icerik) {
    }

    private final JdbcTemplate jdbc;
    private final SohbetServisi sohbet;
    private final KesifController kesif;

    public KullaniciSohbetController(JdbcTemplate jdbc, SohbetServisi sohbet, KesifController kesif) {
        this.jdbc = jdbc;
        this.sohbet = sohbet;
        this.kesif = kesif;
    }

    @PostMapping("/isletmeler/{isletmeId}/sohbet")
    public Map<String, Long> sohbetAc(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        kesif.onayliIsletme(isletmeId);
        return Map.of("sohbetId", sohbet.sohbetBulVeyaAc(ben.getId(), isletmeId));
    }

    @GetMapping("/sohbetler")
    public List<Map<String, Object>> sohbetler(@AuthenticationPrincipal OturumKullanici ben) {
        return jdbc.queryForList("""
                SELECT so.id, i.id AS isletmeId, i.ad AS isletmeAd, i.telefon AS isletmeTelefon,
                       son.icerik AS sonMesaj, son.gonderim AS sonMesajZamani,
                       (son.gonderen_id = so.kullanici_id) AS sonMesajBenden,
                       (SELECT COUNT(*) FROM mesajlar m
                         WHERE m.sohbet_id = so.id AND m.okundu = 0 AND m.gonderen_id <> so.kullanici_id) AS okunmamis
                FROM sohbetler so
                JOIN isletmeler i ON i.id = so.isletme_id
                LEFT JOIN mesajlar son ON son.id = (SELECT MAX(m2.id) FROM mesajlar m2 WHERE m2.sohbet_id = so.id)
                WHERE so.kullanici_id = ?
                ORDER BY COALESCE(son.gonderim, so.olusturma) DESC
                """, ben.getId());
    }

    @GetMapping("/sohbetler/{sohbetId}/mesajlar")
    public List<SohbetServisi.Mesaj> mesajlar(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long sohbetId,
                                              @RequestParam(defaultValue = "0") long sonId) {
        return sohbet.mesajlar(sohbetId, ben.getId(), sonId);
    }

    @PostMapping("/sohbetler/{sohbetId}/mesajlar")
    @ResponseStatus(HttpStatus.CREATED)
    public void gonder(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long sohbetId,
                       @RequestBody MesajIstegi istek) {
        sohbet.gonder(sohbetId, ben.getId(), istek.icerik());
    }

    @GetMapping("/okunmamis")
    public Map<String, Object> okunmamis(@AuthenticationPrincipal OturumKullanici ben) {
        Integer adet = jdbc.queryForObject("""
                SELECT COUNT(*) FROM mesajlar m
                JOIN sohbetler so ON so.id = m.sohbet_id
                WHERE so.kullanici_id = ? AND m.gonderen_id <> ? AND m.okundu = 0
                """, Integer.class, ben.getId(), ben.getId());
        return Map.of("adet", adet == null ? 0 : adet);
    }
}
