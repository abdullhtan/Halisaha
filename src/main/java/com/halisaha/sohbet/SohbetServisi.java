package com.halisaha.sohbet;

import java.time.LocalDateTime;
import java.util.List;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.halisaha.ortak.IsKuraliHatasi;

@Service
public class SohbetServisi {

    public record Mesaj(long id, long gonderenId, String gonderenAd, boolean benim, String icerik,
                        boolean okundu, LocalDateTime gonderim) {
    }

    private record Taraflar(long kullaniciId, long sahipId) {
    }

    private final JdbcTemplate jdbc;

    public SohbetServisi(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public long sohbetBulVeyaAc(long kullaniciId, long isletmeId) {
        // Sohbet yoksa açar, varsa INSERT IGNORE sayesinde hata vermeden geçer
        jdbc.update("INSERT IGNORE INTO sohbetler (kullanici_id, isletme_id) VALUES (?, ?)", kullaniciId, isletmeId);
        // Sohbetin id'sini döner
        return jdbc.queryForObject("SELECT id FROM sohbetler WHERE kullanici_id = ? AND isletme_id = ?",
                Long.class, kullaniciId, isletmeId);
    }

    @Transactional
    public List<Mesaj> mesajlar(long sohbetId, long benId, long sonId) {
        taraflariKontrolEt(sohbetId, benId);
        // Karşı tarafın mesajlarını okundu yapar
        jdbc.update("UPDATE mesajlar SET okundu = 1 WHERE sohbet_id = ? AND gonderen_id <> ? AND okundu = 0",
                sohbetId, benId);
        // Sohbetteki mesajlar (sonId'den sonrakiler, yeni mesajları çekmek için)
        return jdbc.query("""
                SELECT m.id, m.gonderen_id, k.ad_soyad, m.icerik, m.okundu, m.gonderim
                FROM mesajlar m
                JOIN kullanicilar k ON k.id = m.gonderen_id
                WHERE m.sohbet_id = ? AND m.id > ?
                ORDER BY m.id
                LIMIT 500
                """,
                (rs, i) -> new Mesaj(rs.getLong("id"), rs.getLong("gonderen_id"), rs.getString("ad_soyad"),
                        rs.getLong("gonderen_id") == benId, rs.getString("icerik"), rs.getBoolean("okundu"),
                        rs.getTimestamp("gonderim").toLocalDateTime()),
                sohbetId, sonId);
    }

    @Transactional
    public void gonder(long sohbetId, long benId, String icerik) {
        taraflariKontrolEt(sohbetId, benId);
        String metin = icerik == null ? "" : icerik.strip();
        if (metin.isEmpty()) {
            throw IsKuraliHatasi.gecersiz("Mesaj boş olamaz.");
        }
        if (metin.length() > 2000) {
            throw IsKuraliHatasi.gecersiz("Mesaj en fazla 2000 karakter olabilir.");
        }
        // Yeni mesaj ekler
        jdbc.update("INSERT INTO mesajlar (sohbet_id, gonderen_id, icerik) VALUES (?, ?, ?)", sohbetId, benId, metin);
    }

    private void taraflariKontrolEt(long sohbetId, long benId) {
        // Sohbetin kullanıcısını ve işletme sahibini getirir, başkası okuyamasın
        Taraflar t = jdbc.query("""
                SELECT so.kullanici_id, i.sahip_id
                FROM sohbetler so
                JOIN isletmeler i ON i.id = so.isletme_id
                WHERE so.id = ?
                """, (rs, i) -> new Taraflar(rs.getLong(1), rs.getLong(2)), sohbetId)
                .stream().findFirst()
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("Sohbet bulunamadı."));
        if (t.kullaniciId() != benId && t.sahipId() != benId) {
            throw IsKuraliHatasi.bulunamadi("Sohbet bulunamadı.");
        }
    }
}
