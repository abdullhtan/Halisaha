package com.halisaha.ortak;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import com.halisaha.auth.KullaniciDeposu;

/**
 * Giriş oturum (session) çerezi ile tutulur. API adresleri rol ile korunur:
 *  /api/auth/**, /api/konum/**  -> herkese açık
 *  GET /api/isletmeler/**       -> herkese açık (kullanıcı tarafı arama / inceleme)
 *  /api/kullanici/**            -> sadece KULLANICI (randevu, yorum, mesaj)
 *  /api/panel/**                -> sadece ISLETME
 *  /api/admin/**                -> sadece ADMIN
 *  /api/** (geri kalan)         -> giriş yapmış herkes (kullanıcı tarafı buraya eklenecek)
 * HTML/CSS/JS dosyaları herkese açık. Sayfalar giriş yoksa JS ile giriş sayfasına yönlendirir.
 *
 * CSRF: sunucu XSRF-TOKEN çerezini yazar, js/api.js bunu X-XSRF-TOKEN başlığı olarak geri gönderir.
 */
@Configuration
public class GuvenlikAyarlari {

    @Bean
    SecurityFilterChain filtreZinciri(HttpSecurity http) throws Exception {
        var csrfIsleyici = new CsrfTokenRequestAttributeHandler();
        csrfIsleyici.setCsrfRequestAttributeName(null); // token her istekte yüklensin, çerez hep yazılsın

        http
            .csrf(c -> c
                .csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
                .csrfTokenRequestHandler(csrfIsleyici))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/auth/**", "/api/konum/**").permitAll()
                // Kullanıcı tarafı: işletme arama/inceleme herkese açık, randevu/mesaj sadece KULLANICI
                .requestMatchers(HttpMethod.GET, "/api/isletmeler", "/api/isletmeler/**").permitAll()
                .requestMatchers("/api/kullanici/**").hasRole("KULLANICI")
                .requestMatchers("/api/panel/**").hasRole("ISLETME")
                .requestMatchers("/api/admin/**").hasRole("ADMIN")
                .requestMatchers("/api/**").authenticated()
                .anyRequest().permitAll())
            .exceptionHandling(e -> e
                .authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
            .formLogin(f -> f.disable())
            .httpBasic(b -> b.disable())
            .securityContext(s -> s.securityContextRepository(guvenlikBaglamiDeposu()))
            .logout(l -> l
                .logoutUrl("/api/auth/cikis")
                .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.OK)));
        return http.build();
    }

    @Bean
    SecurityContextRepository guvenlikBaglamiDeposu() {
        return new HttpSessionSecurityContextRepository();
    }

    @Bean
    PasswordEncoder sifreleyici() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    UserDetailsService kullaniciDetaylari(KullaniciDeposu depo) {
        return eposta -> depo.epostaIleBul(eposta)
                .orElseThrow(() -> new UsernameNotFoundException("Kullanıcı yok"));
    }

    @Bean
    AuthenticationManager dogrulamaYoneticisi(UserDetailsService uds, PasswordEncoder sifreleyici) {
        var saglayici = new DaoAuthenticationProvider(uds);
        saglayici.setPasswordEncoder(sifreleyici);
        return new ProviderManager(saglayici);
    }
}
