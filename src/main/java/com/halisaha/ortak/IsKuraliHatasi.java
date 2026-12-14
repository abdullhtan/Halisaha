package com.halisaha.ortak;

import org.springframework.http.HttpStatus;

/**
 * Kullanıcıya gösterilecek bir hata. Mesajı olduğu gibi JSON olarak döner:
 * { "mesaj": "..." }
 */
public class IsKuraliHatasi extends RuntimeException {

    private final HttpStatus durum;

    public IsKuraliHatasi(HttpStatus durum, String mesaj) {
        super(mesaj);
        this.durum = durum;
    }

    public HttpStatus getDurum() {
        return durum;
    }

    public static IsKuraliHatasi gecersiz(String mesaj) {
        return new IsKuraliHatasi(HttpStatus.BAD_REQUEST, mesaj);
    }

    public static IsKuraliHatasi bulunamadi(String mesaj) {
        return new IsKuraliHatasi(HttpStatus.NOT_FOUND, mesaj);
    }

    public static IsKuraliHatasi cakisma(String mesaj) {
        return new IsKuraliHatasi(HttpStatus.CONFLICT, mesaj);
    }
}
