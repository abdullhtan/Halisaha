package com.halisaha.isletme;

import java.math.BigDecimal;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * İşletme ekleme / düzenleme formu. Saatler "SS:DD" biçiminde gelir (kapanış en geç "24:00").
 * Konum: il listeden seçilir (id), ilçe ve mahalle adı yazılır; yoksa KonumServisi ekler.
 */
public record IsletmeIstegi(
        @NotBlank(message = "İşletme adı boş olamaz.") @Size(max = 150, message = "İşletme adı en fazla 150 karakter.") String ad,
        @Size(max = 5000, message = "Açıklama en fazla 5000 karakter.") String aciklama,
        @Size(max = 20, message = "Telefon en fazla 20 karakter.") String telefon,
        @Size(max = 255, message = "Adres en fazla 255 karakter.") String adres,
        @NotNull(message = "İl seçilmeli.") Integer ilId,
        @NotBlank(message = "İlçe boş olamaz.") @Size(max = 100, message = "İlçe en fazla 100 karakter.") String ilce,
        @NotBlank(message = "Mahalle boş olamaz.") @Size(max = 150, message = "Mahalle en fazla 150 karakter.") String mahalle,
        @DecimalMin(value = "-90", message = "Enlem geçersiz.") @DecimalMax(value = "90", message = "Enlem geçersiz.") BigDecimal enlem,
        @DecimalMin(value = "-180", message = "Boylam geçersiz.") @DecimalMax(value = "180", message = "Boylam geçersiz.") BigDecimal boylam,
        @NotBlank(message = "Açılış saati boş olamaz.") String acilisSaati,
        @NotBlank(message = "Kapanış saati boş olamaz.") String kapanisSaati,
        @NotNull(message = "Blok süresi boş olamaz.") Integer blokDakika) {
}
