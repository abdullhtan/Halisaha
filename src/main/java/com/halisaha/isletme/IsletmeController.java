package com.halisaha.isletme;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.halisaha.ortak.OturumKullanici;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/panel/isletmeler")
public class IsletmeController {

    private final IsletmeServisi servis;

    public IsletmeController(IsletmeServisi servis) {
        this.servis = servis;
    }

    @GetMapping
    public List<Isletme> listele(@AuthenticationPrincipal OturumKullanici ben) {
        return servis.sahibinIsletmeleri(ben.getId());
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Isletme ekle(@AuthenticationPrincipal OturumKullanici ben, @Valid @RequestBody IsletmeIstegi b) {
        long id = servis.ekle(ben.getId(), b);
        return servis.sahipKontrolluGetir(id, ben.getId());
    }

    @GetMapping("/{id}")
    public Isletme getir(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long id) {
        return servis.sahipKontrolluGetir(id, ben.getId());
    }

    @PutMapping("/{id}")
    public Isletme guncelle(@AuthenticationPrincipal OturumKullanici ben, @PathVariable long id,
                            @Valid @RequestBody IsletmeIstegi b) {
        return servis.guncelle(id, ben.getId(), b);
    }
}
