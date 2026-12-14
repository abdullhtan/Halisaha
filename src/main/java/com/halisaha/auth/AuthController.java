package com.halisaha.auth;

import java.util.Map;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.IsKuraliHatasi;
import com.halisaha.ortak.OturumKullanici;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;

/**
 * POST /api/auth/giris          {eposta, sifre}
 * POST /api/auth/cikis          (GuvenlikAyarlari içinde)
 * GET  /api/auth/ben            giriş yapan kullanıcı, yoksa 401
 * POST /api/auth/kayit          normal kullanıcı kaydı
 * POST /api/auth/isletme-kayit  işletme başvurusu
 * Kayıttan sonra kullanıcı otomatik olarak giriş yapmış olur.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthenticationManager dogrulama;
    private final SecurityContextRepository baglamDeposu;
    private final AuthServisi servis;

    public AuthController(AuthenticationManager dogrulama, SecurityContextRepository baglamDeposu, AuthServisi servis) {
        this.dogrulama = dogrulama;
        this.baglamDeposu = baglamDeposu;
        this.servis = servis;
    }

    @PostMapping("/giris")
    public Map<String, Object> giris(@Valid @RequestBody AuthIstekleri.Giris g,
                                     HttpServletRequest istek, HttpServletResponse cevap) {
        return oturumAc(AuthServisi.epostaDuzenle(g.eposta()), g.sifre(), istek, cevap);
    }

    @GetMapping("/ben")
    public Map<String, Object> ben(@AuthenticationPrincipal OturumKullanici ben) {
        if (ben == null) {
            throw new IsKuraliHatasi(HttpStatus.UNAUTHORIZED, "Giriş yapılmamış.");
        }
        return bilgi(ben);
    }

    @PostMapping("/kayit")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> kayit(@Valid @RequestBody AuthIstekleri.Kayit k,
                                     HttpServletRequest istek, HttpServletResponse cevap) {
        servis.kullaniciKaydet(k);
        return oturumAc(AuthServisi.epostaDuzenle(k.eposta()), k.sifre(), istek, cevap);
    }

    @PostMapping("/isletme-kayit")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, Object> isletmeKayit(@Valid @RequestBody AuthIstekleri.IsletmeKayit k,
                                            HttpServletRequest istek, HttpServletResponse cevap) {
        servis.isletmeKaydet(k);
        return oturumAc(AuthServisi.epostaDuzenle(k.sahip().eposta()), k.sahip().sifre(), istek, cevap);
    }

    private Map<String, Object> oturumAc(String eposta, String sifre, HttpServletRequest istek, HttpServletResponse cevap) {
        Authentication a;
        try {
            a = dogrulama.authenticate(UsernamePasswordAuthenticationToken.unauthenticated(eposta, sifre));
        } catch (AuthenticationException e) {
            throw new IsKuraliHatasi(HttpStatus.UNAUTHORIZED, "E-posta veya şifre hatalı.");
        }
        istek.getSession(true);
        istek.changeSessionId(); // oturum sabitleme saldırısına karşı
        var baglam = SecurityContextHolder.createEmptyContext();
        baglam.setAuthentication(a);
        SecurityContextHolder.setContext(baglam);
        baglamDeposu.saveContext(baglam, istek, cevap);
        return bilgi((OturumKullanici) a.getPrincipal());
    }

    private static Map<String, Object> bilgi(OturumKullanici k) {
        return Map.of("id", k.getId(), "adSoyad", k.getAdSoyad(), "eposta", k.getEposta(), "rol", k.getRol());
    }
}
