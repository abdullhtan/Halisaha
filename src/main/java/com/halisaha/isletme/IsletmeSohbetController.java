package com.halisaha.isletme;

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
 * İşletmenin gelen kutusu.
 * GET  /api/panel/isletmeler/{id}/sohbetler                 sohbet listesi (son mesaj + okunmamış sayısı)
 * GET  /api/panel/sohbetler/{sohbetId}/mesajlar?sonId=0     mesajlar (sonId'den sonrakiler)
 * POST /api/panel/sohbetler/{sohbetId}/mesajlar  {icerik}   mesaj gönder
 */
@RestController
@RequestMapping("/api/panel")
public class IsletmeSohbetController {

    public record MesajIstegi(String icerik) {
    }

    private final JdbcTemplate jdbc;
    private final IsletmeServisi isletmeler;
    private final SohbetServisi sohbet;

    public IsletmeSohbetController(JdbcTemplate jdbc, IsletmeServisi isletmeler, SohbetServisi sohbet) {
        this.jdbc = jdbc;
        this.isletmeler = isletmeler;
        this.sohbet = sohbet;
    }

    @GetMapping("/isletmeler/{isletmeId}/sohbetler")
    public List<Map<String, Object>> sohbetler(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long isletmeId) {
        isletmeler.sahipKontrolluGetir(isletmeId, ben.getId());
        return jdbc.queryForList("""
                SELECT so.id, k.ad_soyad AS kullaniciAd, k.telefon AS kullaniciTelefon,
                       son.icerik AS sonMesaj, son.gonderim AS sonMesajZamani,
                       (son.gonderen_id = so.kullanici_id) AS sonMesajKullanicidan,
                       (SELECT COUNT(*) FROM mesajlar m
                         WHERE m.sohbet_id = so.id AND m.okundu = 0 AND m.gonderen_id = so.kullanici_id) AS okunmamis
                FROM sohbetler so
                JOIN kullanicilar k ON k.id = so.kullanici_id
                LEFT JOIN mesajlar son ON son.id = (SELECT MAX(m2.id) FROM mesajlar m2 WHERE m2.sohbet_id = so.id)
                WHERE so.isletme_id = ?
                ORDER BY COALESCE(son.gonderim, so.olusturma) DESC
                """, isletmeId);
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
}
