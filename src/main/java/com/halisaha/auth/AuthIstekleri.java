package com.halisaha.auth;

import com.halisaha.isletme.IsletmeIstegi;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Giriş/kayıt formlarından gelen JSON gövdeleri. */
public final class AuthIstekleri {

    private AuthIstekleri() {
    }

    public record Giris(
            @NotBlank(message = "E-posta boş olamaz.") String eposta,
            @NotBlank(message = "Şifre boş olamaz.") String sifre) {
    }

    public record Kayit(
            @NotBlank(message = "Ad soyad boş olamaz.") @Size(max = 100, message = "Ad soyad en fazla 100 karakter.") String adSoyad,
            @NotBlank(message = "E-posta boş olamaz.") @Email(message = "E-posta geçersiz.") @Size(max = 150) String eposta,
            @NotBlank(message = "Şifre boş olamaz.") @Size(min = 6, max = 72, message = "Şifre 6-72 karakter olmalı.") String sifre,
            @Size(max = 20, message = "Telefon en fazla 20 karakter.") String telefon) {
    }

    /** İşletme başvurusu: sahibin hesabı + işletmenin bilgileri birlikte gelir. */
    public record IsletmeKayit(
            @Valid @NotNull(message = "Sahip bilgileri eksik.") Kayit sahip,
            @Valid @NotNull(message = "İşletme bilgileri eksik.") IsletmeIstegi isletme) {
    }
}
