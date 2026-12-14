package com.halisaha.konum;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class KonumServisiTest {

    @Test
    void adlarSadelesir() {
        assertEquals("caferağa", KonumServisi.sade("Caferağa Mahallesi"));
        assertEquals("caferağa", KonumServisi.sade("Caferağa Mah."));
        assertEquals("19mayıs", KonumServisi.sade("19 Mayıs Mahallesi"));
        assertEquals("akdurak", KonumServisi.sade("Akdurak Köyü"));
        assertEquals("ışıklar", KonumServisi.sade("IŞIKLAR"));          // Türkçe: I -> ı
        assertEquals("ışıklar", KonumServisi.sade("Işıklar Mahallesi"));
        assertEquals("kadıköy", KonumServisi.sade("Kadıköy"));          // ilçe adındaki "köy" silinmez
        assertEquals("yeniçköy", KonumServisi.sade("Yeniçköy Mahallesi"));
        assertEquals("abımıstıkçakırhüyük", KonumServisi.sade("Abımıstık Mahallesi (Çakırhüyük Köyü)"));
    }
}
