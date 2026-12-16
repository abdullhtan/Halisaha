package com.halisaha.ortak;

import java.util.ArrayList;
import java.util.List;

public final class BlokHesaplayici {

    public record Blok(int baslangic, int bitis) {
        public String baslangicMetin() {
            return Saat.metin(baslangic);
        }

        public String bitisMetin() {
            return Saat.metin(bitis);
        }
    }

    private BlokHesaplayici() {
    }

    public static List<Blok> bloklar(int acilis, int kapanis, int blokDakika) {
        List<Blok> liste = new ArrayList<>();
        if (blokDakika <= 0) {
            return liste;
        }
        for (int bas = acilis; bas + blokDakika <= kapanis; bas += blokDakika) {
            liste.add(new Blok(bas, bas + blokDakika));
        }
        return liste;
    }

    public static boolean gecerliBlokMu(int acilis, int kapanis, int blokDakika, int baslangic, int bitis) {
        return baslangic >= acilis
                && bitis <= kapanis
                && bitis - baslangic == blokDakika
                && (baslangic - acilis) % blokDakika == 0;
    }

    public static void ayarlariDogrula(int acilis, int kapanis, int blokDakika) {
        if (blokDakika < 30 || blokDakika > 180) {
            throw IsKuraliHatasi.gecersiz("Blok süresi 30 ile 180 dakika arasında olmalı.");
        }
        if (kapanis <= acilis) {
            throw IsKuraliHatasi.gecersiz("Kapanış saati açılış saatinden sonra olmalı (en geç 24:00).");
        }
        if (kapanis - acilis < blokDakika) {
            throw IsKuraliHatasi.gecersiz("Açılış ve kapanış arasına en az bir blok sığmalı.");
        }
    }
}
