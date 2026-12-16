package com.halisaha.ortak;

import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class HataYonetici {

    private static final Logger log = LoggerFactory.getLogger(HataYonetici.class);

    @ExceptionHandler(IsKuraliHatasi.class)
    public ResponseEntity<Map<String, String>> isKurali(IsKuraliHatasi e) {
        return cevap(e.getDurum(), e.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, String>> dogrulama(MethodArgumentNotValidException e) {
        var hata = e.getBindingResult().getFieldErrors().stream().findFirst();
        String mesaj = hata.map(h -> h.getDefaultMessage()).orElse("Form bilgileri geçersiz.");
        return cevap(HttpStatus.BAD_REQUEST, mesaj);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentTypeMismatchException.class,
            ServletRequestBindingException.class, MissingServletRequestPartException.class})
    public ResponseEntity<Map<String, String>> okunamadi(Exception e) {
        return cevap(HttpStatus.BAD_REQUEST, "Gönderilen bilgiler okunamadı.");
    }

    @ExceptionHandler(EmptyResultDataAccessException.class)
    public ResponseEntity<Map<String, String>> kayitYok(EmptyResultDataAccessException e) {
        return cevap(HttpStatus.NOT_FOUND, "Kayıt bulunamadı.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> butunluk(DataIntegrityViolationException e) {
        log.warn("Veritabanı kısıtı: {}", e.getMostSpecificCause().getMessage());
        return cevap(HttpStatus.CONFLICT, "İşlem veritabanı kurallarına takıldı (kayıt başka bir kayıtla bağlantılı ya da tekrar ediyor).");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String, String>> buyukDosya(MaxUploadSizeExceededException e) {
        return cevap(HttpStatus.PAYLOAD_TOO_LARGE, "Dosya en fazla 5 MB olabilir.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<Map<String, String>> yok(NoResourceFoundException e) {
        return cevap(HttpStatus.NOT_FOUND, "Sayfa bulunamadı.");
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<Map<String, String>> beklenmeyen(Exception e) {
        log.error("Beklenmeyen hata", e);
        return cevap(HttpStatus.INTERNAL_SERVER_ERROR, "Beklenmeyen bir hata oluştu.");
    }

    private static ResponseEntity<Map<String, String>> cevap(HttpStatus durum, String mesaj) {
        return ResponseEntity.status(durum).body(Map.of("mesaj", mesaj));
    }
}
