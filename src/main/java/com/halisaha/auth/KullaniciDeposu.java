package com.halisaha.auth;

import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import com.halisaha.ortak.OturumKullanici;

@Repository
public class KullaniciDeposu {

    private final JdbcTemplate jdbc;

    public KullaniciDeposu(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<OturumKullanici> epostaIleBul(String eposta) {
        // Giriş yaparken e-postaya göre kullanıcıyı ve şifre hash'ini getirir
        return jdbc.query("""
                SELECT id, ad_soyad, eposta, sifre, rol
                FROM kullanicilar
                WHERE eposta = ?
                """,
                (rs, i) -> new OturumKullanici(rs.getLong("id"), rs.getString("ad_soyad"),
                        rs.getString("eposta"), rs.getString("sifre"), rs.getString("rol")),
                eposta).stream().findFirst();
    }

    public boolean epostaVarMi(String eposta) {
        // Kayıt olurken bu e-posta daha önce alınmış mı diye sayar
        Integer adet = jdbc.queryForObject("SELECT COUNT(*) FROM kullanicilar WHERE eposta = ?", Integer.class, eposta);
        return adet != null && adet > 0;
    }

    public long ekle(String adSoyad, String eposta, String sifreHash, String telefon, String rol) {
        var anahtar = new GeneratedKeyHolder();
        // Yeni kullanıcıyı ekler ve oluşan id'yi geri alır (şifre BCrypt hash'i olarak kaydedilir)
        jdbc.update(con -> {
            var ps = con.prepareStatement("""
                    INSERT INTO kullanicilar (ad_soyad, eposta, sifre, telefon, rol)
                    VALUES (?, ?, ?, ?, ?)
                    """, new String[] {"id"});
            ps.setString(1, adSoyad);
            ps.setString(2, eposta);
            ps.setString(3, sifreHash);
            ps.setString(4, telefon);
            ps.setString(5, rol);
            return ps;
        }, anahtar);
        return anahtar.getKey().longValue();
    }
}
