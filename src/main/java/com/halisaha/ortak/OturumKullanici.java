package com.halisaha.ortak;

import java.util.Collection;
import java.util.List;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

/**
 * Giriş yapmış kullanıcı. Controller'larda şöyle alınır:
 * {@code @AuthenticationPrincipal OturumKullanici ben}
 */
public class OturumKullanici implements UserDetails {

    private final long id;
    private final String adSoyad;
    private final String eposta;
    private final String sifreHash;
    private final String rol; // KULLANICI, ISLETME, ADMIN

    public OturumKullanici(long id, String adSoyad, String eposta, String sifreHash, String rol) {
        this.id = id;
        this.adSoyad = adSoyad;
        this.eposta = eposta;
        this.sifreHash = sifreHash;
        this.rol = rol;
    }

    public long getId() {
        return id;
    }

    public String getAdSoyad() {
        return adSoyad;
    }

    public String getEposta() {
        return eposta;
    }

    public String getRol() {
        return rol;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + rol));
    }

    @Override
    public String getPassword() {
        return sifreHash;
    }

    @Override
    public String getUsername() {
        return eposta;
    }
}
