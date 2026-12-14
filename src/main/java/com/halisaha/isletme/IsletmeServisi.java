package com.halisaha.isletme;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.halisaha.konum.KonumServisi;
import com.halisaha.ortak.BlokHesaplayici;
import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.Saat;

@Service
public class IsletmeServisi {

    private final IsletmeDeposu depo;
    private final KonumServisi konum;

    public IsletmeServisi(IsletmeDeposu depo, KonumServisi konum) {
        this.depo = depo;
        this.konum = konum;
    }

    public List<Isletme> sahibinIsletmeleri(long sahipId) {
        return depo.sahibinIsletmeleri(sahipId);
    }

    /**
     * İşletmeyi getirir, ama sadece giriş yapan kişi sahibiyse. Panelin her işleminde önce bu çağrılır,
     * böylece bir işletme sahibi başka işletmenin verisine ulaşamaz.
     */
    public Isletme sahipKontrolluGetir(long isletmeId, long sahipId) {
        return depo.bul(isletmeId)
                .filter(i -> i.sahipId() == sahipId)
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("İşletme bulunamadı."));
    }

    @Transactional
    public long ekle(long sahipId, IsletmeIstegi b) {
        dogrula(b);
        int mahalleId = konum.mahalleBulVeyaEkle(b.ilId(), b.ilce(), b.mahalle());
        return depo.ekle(sahipId, b, mahalleId);
    }

    @Transactional
    public Isletme guncelle(long isletmeId, long sahipId, IsletmeIstegi b) {
        Isletme eski = sahipKontrolluGetir(isletmeId, sahipId);
        dogrula(b);

        int acilis = Saat.dakika(b.acilisSaati());
        int kapanis = Saat.dakika(b.kapanisSaati());
        boolean saatlerDegisti = acilis != eski.acilisDakika() || kapanis != eski.kapanisDakika()
                || b.blokDakika() != eski.blokDakika();
        if (saatlerDegisti) {
            // İleri tarihli randevular yeni bloklara uymuyorsa değişikliğe izin verme.
            // Aksi halde eski ve yeni bloklar üst üste binebilir (örn. 19:30-21:00 ile 20:00-21:00).
            long uymayan = depo.gelecekAktifRandevuSaatleri(isletmeId).stream()
                    .filter(r -> !BlokHesaplayici.gecerliBlokMu(acilis, kapanis, b.blokDakika(), r[0], r[1]))
                    .count();
            if (uymayan > 0) {
                throw IsKuraliHatasi.cakisma("Yeni çalışma saatlerine uymayan " + uymayan
                        + " ileri tarihli aktif randevu var. Önce bu randevular bitmeli ya da iptal edilmeli.");
            }
        }

        // Reddedilen işletme bilgilerini düzeltirse yeniden onaya düşer.
        String durum = "REDDEDILDI".equals(eski.durum()) ? "BEKLEMEDE" : eski.durum();
        int mahalleId = konum.mahalleBulVeyaEkle(b.ilId(), b.ilce(), b.mahalle());
        depo.guncelle(isletmeId, b, mahalleId, durum);
        return depo.bul(isletmeId).orElseThrow();
    }

    private void dogrula(IsletmeIstegi b) {
        BlokHesaplayici.ayarlariDogrula(Saat.dakika(b.acilisSaati()), Saat.dakika(b.kapanisSaati()), b.blokDakika());
        if ((b.enlem() == null) != (b.boylam() == null)) {
            throw IsKuraliHatasi.gecersiz("Konum için enlem ve boylam birlikte girilmeli.");
        }
    }
}
