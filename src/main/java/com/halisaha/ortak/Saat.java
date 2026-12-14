package com.halisaha.ortak;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * Saatleri gün başından itibaren dakika olarak tutar (09:00 = 540, 24:00 = 1440).
 *
 * Neden LocalTime değil: veritabanında kapanış saati varsayılan olarak '24:00:00'.
 * MySQL bunu kabul ediyor ama Java'nın LocalTime sınıfı en fazla 23:59'u gösterebiliyor.
 * Bu yüzden TIME sütunlarını metin olarak okuyup (rs.getString) bu sınıfla dakikaya çeviriyoruz.
 */
public final class Saat {

    public static final int GUN_SONU = 24 * 60;

    /** Bütün "bugün / şu an" hesapları Türkiye saatine göre yapılır. */
    public static final ZoneId BOLGE = ZoneId.of("Europe/Istanbul");

    private Saat() {
    }

    public static LocalDate bugun() {
        return LocalDate.now(BOLGE);
    }

    /** Şu anki saat, gün başından itibaren dakika. */
    public static int simdiDakika() {
        LocalTime t = LocalTime.now(BOLGE);
        return t.getHour() * 60 + t.getMinute();
    }

    /** Verilen gün ve saatte başlayan randevu henüz başlamadı mı? */
    public static boolean gelecekteMi(LocalDate tarih, int baslangicDakika) {
        LocalDate bugun = bugun();
        return tarih.isAfter(bugun) || (tarih.equals(bugun) && baslangicDakika > simdiDakika());
    }

    /** "09:00", "09:00:00" veya "24:00:00" -> dakika. */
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

    /** Dakika -> "09:00" (1440 -> "24:00"). */
    public static String metin(int dakika) {
        return String.format("%02d:%02d", dakika / 60, dakika % 60);
    }

    /** Dakika -> MySQL TIME değeri "09:00:00". */
    public static String sql(int dakika) {
        return metin(dakika) + ":00";
    }
}
