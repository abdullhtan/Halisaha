package com.halisaha.ortak;

import java.nio.file.Path;
import java.nio.file.Paths;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Yüklenen fotoğrafları /uploads/... adresinden sunar. */
@Configuration
public class WebAyarlari implements WebMvcConfigurer {

    private final Path yuklemeKlasoru;

    public WebAyarlari(@Value("${halisaha.yukleme-klasoru}") String klasor) {
        this.yuklemeKlasoru = Paths.get(klasor).toAbsolutePath().normalize();
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry kayit) {
        kayit.addResourceHandler("/uploads/**")
                .addResourceLocations(yuklemeKlasoru.toUri().toString());
    }
}
