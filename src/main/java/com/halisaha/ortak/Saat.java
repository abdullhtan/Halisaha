package com.halisaha.ortak;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

public final class Saat {

    public static final int GUN_SONU = 24 * 60;

    public static final ZoneId BOLGE = ZoneId.of("Europe/Istanbul");

    private Saat() {
    }

    public static LocalDate bugun() {
        return LocalDate.now(BOLGE);
    }

    public static int simdiDakika() {
        LocalTime t = LocalTime.now(BOLGE);
        return t.getHour() * 60 + t.getMinute();
    }

    public static boolean gelecekteMi(LocalDate tarih, int baslangicDakika) {
        LocalDate bugun = bugun();
        return tarih.isAfter(bugun) || (tarih.equals(bugun) && baslangicDakika > simdiDakika());
    }

    public static int dakika(String metin) {
        if (metin == null || !metin.matches("\\d{1,2}:\\d{2}(:\\d{2})?")) {
            throw IsKuraliHatasi.gecersiz("Saat SS:DD biçiminde olmalı: " + metin);
        }
        String[] p = metin.split(":");
        int saat = Integer.parseInt(p[0]);
        int dk = Integer.parseInt(p[1]);
        int toplam = saat * 60 + dk;
        if (dk > 59 || toplam > GUN_SONU) {
            throw IsKuraliHatasi.gecersiz("Geçersiz saat: " + metin);
        }
        return toplam;
    }

    public static String metin(int dakika) {
        return String.format("%02d:%02d", dakika / 60, dakika % 60);
    }

    public static String sql(int dakika) {
        return metin(dakika) + ":00";
    }
}
