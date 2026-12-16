package com.halisaha.isletme;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Optional;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Repository;

import com.halisaha.ortak.Saat;

@Repository
public class IsletmeDeposu {

    // İşletmeyi mahalle, ilçe ve il adlarıyla getiren ortak SELECT (isletmeler-mahalleler-ilceler-iller JOIN)
    private static final String SECIM = """
            SELECT i.id, i.sahip_id, i.ad, i.aciklama, i.telefon, i.adres,
                   i.mahalle_id, m.ad AS mahalle, ilce.id AS ilce_id, ilce.ad AS ilce, il.id AS il_id, il.ad AS il,
                   i.enlem, i.boylam, i.acilis_saati, i.kapanis_saati, i.blok_dakika, i.durum, i.olusturma
            FROM isletmeler i
            JOIN mahalleler m ON m.id = i.mahalle_id
            JOIN ilceler ilce ON ilce.id = m.ilce_id
            JOIN iller il     ON il.id = ilce.il_id
            """;

    private final JdbcTemplate jdbc;

    public IsletmeDeposu(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public List<Isletme> sahibinIsletmeleri(long sahipId) {
        // İşletme sahibinin kendi işletmeleri
        return jdbc.query(SECIM + " WHERE i.sahip_id = ? ORDER BY i.id", IsletmeDeposu::satir, sahipId);
    }

    public Optional<Isletme> bul(long id) {
        // Tek bir işletmeyi id ile getirir
        return jdbc.query(SECIM + " WHERE i.id = ?", IsletmeDeposu::satir, id).stream().findFirst();
    }

    public boolean mahalleVarMi(int mahalleId) {
        // Seçilen mahalle tabloda var mı kontrol eder
        Integer adet = jdbc.queryForObject("SELECT COUNT(*) FROM mahalleler WHERE id = ?", Integer.class, mahalleId);
        return adet != null && adet > 0;
    }

    public long ekle(long sahipId, IsletmeIstegi b) {
        var anahtar = new GeneratedKeyHolder();
        // Yeni işletme ekler, durum BEKLEMEDE başlar (admin onaylayınca sitede görünür)
        jdbc.update(con -> {
            var ps = con.prepareStatement("""
                    INSERT INTO isletmeler
                      (sahip_id, ad, aciklama, telefon, adres, mahalle_id, enlem, boylam,
                       acilis_saati, kapanis_saati, blok_dakika, durum)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'BEKLEMEDE')
                    """, new String[] {"id"});
            ps.setLong(1, sahipId);
            ps.setString(2, b.ad().trim());
            ps.setString(3, bosIseNull(b.aciklama()));
            ps.setString(4, bosIseNull(b.telefon()));
            ps.setString(5, bosIseNull(b.adres()));
            ps.setInt(6, b.mahalleId());
            ps.setObject(7, b.enlem(), Types.DECIMAL);
            ps.setObject(8, b.boylam(), Types.DECIMAL);
            ps.setString(9, Saat.sql(Saat.dakika(b.acilisSaati())));
            ps.setString(10, Saat.sql(Saat.dakika(b.kapanisSaati())));
            ps.setInt(11, b.blokDakika());
            return ps;
        }, anahtar);
        return anahtar.getKey().longValue();
    }

    public void guncelle(long id, IsletmeIstegi b, String durum) {
        // İşletme bilgilerini günceller
        jdbc.update("""
                UPDATE isletmeler
                SET ad = ?, aciklama = ?, telefon = ?, adres = ?, mahalle_id = ?, enlem = ?, boylam = ?,
                    acilis_saati = ?, kapanis_saati = ?, blok_dakika = ?, durum = ?
                WHERE id = ?
                """,
                b.ad().trim(), bosIseNull(b.aciklama()), bosIseNull(b.telefon()), bosIseNull(b.adres()),
                b.mahalleId(), b.enlem(), b.boylam(),
                Saat.sql(Saat.dakika(b.acilisSaati())), Saat.sql(Saat.dakika(b.kapanisSaati())),
                b.blokDakika(), durum, id);
    }

    public int durumDegistir(long id, String durum) {
        // Admin onaylayınca ya da reddedince işletmenin durumunu değiştirir
        return jdbc.update("UPDATE isletmeler SET durum = ? WHERE id = ?", durum, id);
    }

    public List<java.util.Map<String, Object>> adminListesi(String durum) {
        // Admin listesi: işletme, sahibinin bilgileri ve saha sayısı (alt sorgu ile)
        String sql = """
                SELECT i.id, i.ad, i.durum, i.telefon, i.adres, i.olusturma,
                       m.ad AS mahalle, ilce.ad AS ilce, il.ad AS il,
                       k.ad_soyad AS sahip, k.eposta AS sahipEposta, k.telefon AS sahipTelefon,
                       (SELECT COUNT(*) FROM sahalar s WHERE s.isletme_id = i.id) AS sahaSayisi
                FROM isletmeler i
                JOIN kullanicilar k ON k.id = i.sahip_id
                JOIN mahalleler m ON m.id = i.mahalle_id
                JOIN ilceler ilce ON ilce.id = m.ilce_id
                JOIN iller il     ON il.id = ilce.il_id
                """;
        if (durum == null) {
            // Filtre yoksa hepsi gelir, FIELD ile önce bekleyenler sıralanır
            return jdbc.queryForList(sql + " ORDER BY FIELD(i.durum, 'BEKLEMEDE', 'ONAYLI', 'REDDEDILDI'), i.olusturma DESC");
        }
        // Sadece seçilen durumdaki işletmeler
        return jdbc.queryForList(sql + " WHERE i.durum = ? ORDER BY i.olusturma DESC", durum);
    }

    public List<int[]> gelecekAktifRandevuSaatleri(long isletmeId) {
        // İşletmenin ileri tarihli aktif randevu saatleri (çalışma saati değişince bu randevular yeni saatlere uyuyor mu diye bakılır)
        return jdbc.query("""
                SELECT r.baslangic, r.bitis
                FROM randevular r
                JOIN sahalar s ON s.id = r.saha_id
                WHERE s.isletme_id = ? AND r.durum = 'AKTIF'
                  AND (r.tarih > ? OR (r.tarih = ? AND r.bitis > ?))
                """,
                (rs, i) -> new int[] {Saat.dakika(rs.getString("baslangic")), Saat.dakika(rs.getString("bitis"))},
                isletmeId, Saat.bugun(), Saat.bugun(), Saat.sql(Saat.simdiDakika()));
    }

    static Isletme satir(ResultSet rs, int i) throws SQLException {
        return new Isletme(
                rs.getLong("id"), rs.getLong("sahip_id"), rs.getString("ad"), rs.getString("aciklama"),
                rs.getString("telefon"), rs.getString("adres"),
                rs.getInt("mahalle_id"), rs.getString("mahalle"), rs.getInt("ilce_id"), rs.getString("ilce"),
                rs.getInt("il_id"), rs.getString("il"),
                rs.getBigDecimal("enlem"), rs.getBigDecimal("boylam"),
                Saat.metin(Saat.dakika(rs.getString("acilis_saati"))),
                Saat.metin(Saat.dakika(rs.getString("kapanis_saati"))),
                rs.getInt("blok_dakika"), rs.getString("durum"),
                rs.getTimestamp("olusturma").toLocalDateTime());
    }

    static String bosIseNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
