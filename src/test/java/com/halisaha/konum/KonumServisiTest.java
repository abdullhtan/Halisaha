package com.halisaha.konum;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import org.junit.jupiter.api.Test;

import com.halisaha.ortak.IsKuraliHatasi;

class KonumServisiTest {

    @Test
    void adlarDuzenlenir() {
        assertEquals("Kadıköy", KonumServisi.adDuzenle("  kadıköy ", 100, "İlçe"));
        assertEquals("İnciraltı Mahallesi", KonumServisi.adDuzenle("İNCİRALTI   mahallesi", 150, "Mahalle"));
        assertEquals("Işıklar", KonumServisi.adDuzenle("IŞIKLAR", 150, "Mahalle"));
        assertEquals("19 Mayıs", KonumServisi.adDuzenle("19 mayıs", 150, "Mahalle"));
    }

    @Test
    void bosVeUzunAdReddedilir() {
        assertThrows(IsKuraliHatasi.class, () -> KonumServisi.adDuzenle("   ", 100, "İlçe"));
        assertThrows(IsKuraliHatasi.class, () -> KonumServisi.adDuzenle("a".repeat(101), 100, "İlçe"));
    }
}
