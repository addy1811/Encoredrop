package com.encoredrop.auth.config;

import com.encoredrop.auth.security.JwtAuthenticationFilter;
import com.encoredrop.auth.security.JwtService;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService) throws Exception {
        http
                // Stateless token API: no browser session, so no CSRF cookie to protect.
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.POST,
                                "/api/auth/register",
                                "/api/auth/register-organizer",
                                "/api/auth/login",
                                "/api/auth/refresh").permitAll()
                        // Spring forwards internally to /error when validation fails; if that
                        // were protected, a bad request would show up as a confusing 401.
                        .requestMatchers("/error").permitAll()
                        // Docker's healthcheck hits this with no token — must stay open, or
                        // this service can never report itself as healthy to Compose.
                        .requestMatchers("/actuator/health").permitAll()
                        // Organizers and admins look up buyers' names for the sales log
                        .requestMatchers(HttpMethod.POST, "/api/auth/users/lookup").hasAnyRole("ORGANIZER", "ADMIN")
                        .anyRequest().authenticated())
                // Plain 401 (not Spring's default 403) when no valid token is sent.
                .exceptionHandling(ex -> ex.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .addFilterBefore(new JwtAuthenticationFilter(jwtService), UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }
}