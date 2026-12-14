package com.halisaha.ortak;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class BlokHesaplayiciTest {

    @Test
    void varsayilanAyarlarlaOnBlokCikar() {
        var bloklar = BlokHesaplayici.bloklar(Saat.dakika("09:00"), Saat.dakika("24:00:00"), 90);
        assertEquals(10, bloklar.size());
        assertEquals("09:00", bloklar.get(0).baslangicMetin());
        assertEquals("22:30", bloklar.get(9).baslangicMetin());
        assertEquals("24:00", bloklar.get(9).bitisMetin());
    }

    @Test
    void artanSureBlokOlmaz() {
        // 10:00-23:00 arası 90 dk: 8 blok (son blok 20:30-22:00), 22:00-23:00 boşta kalır
        var bloklar = BlokHesaplayici.bloklar(600, 1380, 90);
        assertEquals(8, bloklar.size());
        assertEquals("22:00", bloklar.get(7).bitisMetin());
    }

    @Test
    void blokUyumuKontrolu() {
        assertTrue(BlokHesaplayici.gecerliBlokMu(540, 1440, 90, Saat.dakika("19:30"), Saat.dakika("21:00")));
        assertFalse(BlokHesaplayici.gecerliBlokMu(540, 1440, 60, Saat.dakika("19:30"), Saat.dakika("21:00")));
        assertFalse(BlokHesaplayici.gecerliBlokMu(600, 1440, 90, Saat.dakika("09:00"), Saat.dakika("10:30")));
    }

    @Test
    void hataliAyarlarReddedilir() {
        assertThrows(IsKuraliHatasi.class, () -> BlokHesaplayici.ayarlariDogrula(600, 540, 90));
        assertThrows(IsKuraliHatasi.class, () -> BlokHesaplayici.ayarlariDogrula(540, 1440, 20));
        assertThrows(IsKuraliHatasi.class, () -> BlokHesaplayici.ayarlariDogrula(540, 600, 90));
        assertThrows(IsKuraliHatasi.class, () -> Saat.dakika("24:30"));
        assertThrows(IsKuraliHatasi.class, () -> Saat.dakika("12:75"));
    }
}
