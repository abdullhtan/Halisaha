package com.halisaha.admin;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.isletme.IsletmeDeposu;
import com.halisaha.ortak.IsKuraliHatasi;

/**
 * Basit admin sayfası: işletme başvurularını onaylama / reddetme.
 * GET  /api/admin/isletmeler?durum=BEKLEMEDE
 * POST /api/admin/isletmeler/{id}/durum   {"durum": "ONAYLI" | "REDDEDILDI" | "BEKLEMEDE"}
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private static final Set<String> DURUMLAR = Set.of("BEKLEMEDE", "ONAYLI", "REDDEDILDI");

    public record DurumIstegi(String durum) {
    }

    private final IsletmeDeposu isletmeler;

    public AdminController(IsletmeDeposu isletmeler) {
        this.isletmeler = isletmeler;
    }

    @GetMapping("/isletmeler")
    public List<Map<String, Object>> isletmeler(@RequestParam(required = false) String durum) {
        if (durum != null && !durum.isBlank() && !DURUMLAR.contains(durum)) {
            throw IsKuraliHatasi.gecersiz("Geçersiz durum.");
        }
        return isletmeler.adminListesi(durum == null || durum.isBlank() ? null : durum);
    }

    @PostMapping("/isletmeler/{id}/durum")
    public void durumDegistir(@PathVariable long id, @RequestBody DurumIstegi istek) {
        if (istek.durum() == null || !DURUMLAR.contains(istek.durum())) {
            throw IsKuraliHatasi.gecersiz("Geçersiz durum.");
        }
        if (isletmeler.durumDegistir(id, istek.durum()) == 0) {
            throw IsKuraliHatasi.bulunamadi("İşletme bulunamadı.");
        }
    }
}
