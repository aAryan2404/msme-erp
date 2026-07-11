package com.msmeerp.erp.security;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Stateless JWT-bearer API: no session, no CSRF (there's no browser
 * session/cookie for CSRF to target), authentication is entirely
 * delegated to JwtAuthenticationFilter reading the Authorization header.
 *
 * Only /api/auth/login is public - deliberately NOT /api/auth/** as a
 * whole, since that would also blanket-exempt /api/auth/me (and any
 * future authenticated endpoint added under /api/auth), which must stay
 * behind authentication.
 */
@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final RestAuthenticationEntryPoint restAuthenticationEntryPoint;
    private final RestAccessDeniedHandler restAccessDeniedHandler;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(
                        session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(
                        auth ->
                                auth.requestMatchers(
                                                "/api/auth/login",
                                                "/docs/**",
                                                "/v3/api-docs/**",
                                                "/swagger-ui/**",
                                                "/actuator/health")
                                        .permitAll()
                                        .anyRequest()
                                        .authenticated())
                .exceptionHandling(
                        exceptionHandling ->
                                exceptionHandling
                                        .authenticationEntryPoint(restAuthenticationEntryPoint)
                                        .accessDeniedHandler(restAccessDeniedHandler))
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * JwtAuthenticationFilter is @Component (so it's injectable here) AND a
     * Filter, which makes Spring Boot auto-register it a SECOND time as a
     * plain servlet-container filter, completely outside this
     * SecurityFilterChain - running once via that automatic registration,
     * then again via addFilterBefore above. The first (outer, generic) run
     * authenticates and populates SecurityContextHolder, but Spring
     * Security's own internal context handling resets the context the
     * moment the request enters FilterChainProxy, and depending on
     * ordering that reset can land after the outer run's authentication
     * and before the real work happens - net result: a request with a
     * genuinely valid token gets treated as unauthenticated
     * (AuthControllerIntegrationTest.me_withAValidToken... caught this).
     * Disabling the automatic registration below is the standard fix so
     * this filter runs exactly once, exactly where addFilterBefore puts it.
     */
    @Bean
    public FilterRegistrationBean<JwtAuthenticationFilter> disableAutomaticJwtFilterRegistration(
            JwtAuthenticationFilter filter) {
        FilterRegistrationBean<JwtAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }
}
