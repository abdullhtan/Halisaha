package com.halisaha.auth;

import java.util.Locale;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.halisaha.isletme.IsletmeServisi;
import com.halisaha.ortak.IsKuraliHatasi;

@Service
public class AuthServisi {

    private final KullaniciDeposu kullanicilar;
    private final IsletmeServisi isletmeServisi;
    private final PasswordEncoder sifreleyici;

    public AuthServisi(KullaniciDeposu kullanicilar, IsletmeServisi isletmeServisi, PasswordEncoder sifreleyici) {
        this.kullanicilar = kullanicilar;
        this.isletmeServisi = isletmeServisi;
        this.sifreleyici = sifreleyici;
    }

    /** Normal kullanıcı kaydı (rol = KULLANICI). Kullanıcı tarafı bunu kullanır. */
    @Transactional
    public long kullaniciKaydet(AuthIstekleri.Kayit k) {
        return kaydet(k, "KULLANICI");
    }

    /**
     * İşletme başvurusu: önce rolü ISLETME olan kullanıcı, sonra durumu BEKLEMEDE olan işletme eklenir.
     * İkisi tek transaction içinde: işletme eklenemezse kullanıcı da eklenmez.
     */
    @Transactional
    public long isletmeKaydet(AuthIstekleri.IsletmeKayit k) {
        long sahipId = kaydet(k.sahip(), "ISLETME");
        isletmeServisi.ekle(sahipId, k.isletme());
        return sahipId;
    }

    private long kaydet(AuthIstekleri.Kayit k, String rol) {
        String eposta = epostaDuzenle(k.eposta());
        if (kullanicilar.epostaVarMi(eposta)) {
            throw IsKuraliHatasi.cakisma("Bu e-posta ile zaten bir hesap var.");
        }
        String telefon = k.telefon() == null || k.telefon().isBlank() ? null : k.telefon().trim();
        return kullanicilar.ekle(k.adSoyad().trim(), eposta, sifreleyici.encode(k.sifre()), telefon, rol);
    }

    static String epostaDuzenle(String eposta) {
        return eposta.trim().toLowerCase(Locale.ROOT);
    }
}
