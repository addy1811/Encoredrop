package com.encoredrop.auth.security;
 
import io.jsonwebtoken.Claims;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
 
import java.io.IOException;
import java.util.List;
import java.util.Optional;
 
/**
 * Reads "Authorization: Bearer <access token>" and, if valid, marks the
 * request as authenticated. Invalid or missing tokens are simply ignored
 * here — the authorization rules in SecurityConfig then reject the request
 * if it targets a protected endpoint.
 *
 * Deliberately NOT a @Component: Spring Boot would auto-register any Filter
 * bean as a servlet filter AND SecurityConfig adds it to the security
 * chain, so it would run twice. SecurityConfig creates the one instance.
 */
public class JwtAuthenticationFilter extends OncePerRequestFilter {
 
    private static final String BEARER_PREFIX = "Bearer ";
 
    private final JwtService jwtService;
 
    public JwtAuthenticationFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }
 
    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader("Authorization");
 
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            String token = header.substring(BEARER_PREFIX.length());
            Optional<Claims> claims = jwtService.parse(token, JwtService.TYPE_ACCESS);
 
            if (claims.isPresent()) {
                String role = claims.get().get("role", String.class);
                var authentication = new UsernamePasswordAuthenticationToken(
                        claims.get().getSubject(),   // principal = the user's id
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role)));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            }
        }
 
        chain.doFilter(request, response);
    }
}