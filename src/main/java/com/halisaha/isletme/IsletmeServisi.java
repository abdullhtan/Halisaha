package com.halisaha.isletme;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.halisaha.ortak.BlokHesaplayici;
import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.Saat;

@Service
public class IsletmeServisi {

    private final IsletmeDeposu depo;
    public IsletmeServisi(IsletmeDeposu depo) {
        this.depo = depo;
    }

    public List<Isletme> sahibinIsletmeleri(long sahipId) {
        return depo.sahibinIsletmeleri(sahipId);
    }

    public Isletme sahipKontrolluGetir(long isletmeId, long sahipId) {
        return depo.bul(isletmeId)
                .filter(i -> i.sahipId() == sahipId)
                .orElseThrow(() -> IsKuraliHatasi.bulunamadi("İşletme bulunamadı."));
    }

    @Transactional
    public long ekle(long sahipId, IsletmeIstegi b) {
        dogrula(b);
        return depo.ekle(sahipId, b);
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
            long uymayan = depo.gelecekAktifRandevuSaatleri(isletmeId).stream()
                    .filter(r -> !BlokHesaplayici.gecerliBlokMu(acilis, kapanis, b.blokDakika(), r[0], r[1]))
                    .count();
            if (uymayan > 0) {
                throw IsKuraliHatasi.cakisma("Yeni çalışma saatlerine uymayan " + uymayan
                        + " ileri tarihli aktif randevu var. Önce bu randevular bitmeli ya da iptal edilmeli.");
            }
        }

        String durum = "REDDEDILDI".equals(eski.durum()) ? "BEKLEMEDE" : eski.durum();
        depo.guncelle(isletmeId, b, durum);
        return depo.bul(isletmeId).orElseThrow();
    }

    private void dogrula(IsletmeIstegi b) {
        BlokHesaplayici.ayarlariDogrula(Saat.dakika(b.acilisSaati()), Saat.dakika(b.kapanisSaati()), b.blokDakika());
        if (!depo.mahalleVarMi(b.mahalleId())) {
            throw IsKuraliHatasi.gecersiz("Seçilen mahalle bulunamadı.");
        }
        if ((b.enlem() == null) != (b.boylam() == null)) {
            throw IsKuraliHatasi.gecersiz("Konum için enlem ve boylam birlikte girilmeli.");
        }
    }
}
