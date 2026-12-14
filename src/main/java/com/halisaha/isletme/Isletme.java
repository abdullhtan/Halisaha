package com.halisaha.isletme;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.halisaha.ortak.Saat;

/** isletmeler tablosundaki bir satır + konum adları (mahalle, ilçe, il). */
public record Isletme(
        long id,
        long sahipId,
        String ad,
        String aciklama,
        String telefon,
        String adres,
        int mahalleId,
        String mahalle,
        int ilceId,
        String ilce,
        int ilId,
        String il,
        BigDecimal enlem,
        BigDecimal boylam,
        String acilisSaati,
        String kapanisSaati,
        int blokDakika,
        String durum,
        LocalDateTime olusturma) {

    @JsonIgnore
    public int acilisDakika() {
        return Saat.dakika(acilisSaati);
    }

    @JsonIgnore
    public int kapanisDakika() {
        return Saat.dakika(kapanisSaati);
    }
}
