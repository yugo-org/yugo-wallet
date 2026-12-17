package com.yugo.wallet.security;

import com.yugo.common.util.JwtUtils;
import io.jsonwebtoken.io.IOException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.util.List;
import java.util.UUID;

@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    @Value("${internal.api.secret}")
    private String internalSecret;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException, java.io.IOException {

        String token = getTokenFromRequest(request);

        if (token != null && JwtUtils.validateToken(token)) {
            UUID userId = JwtUtils.getUserIdFromToken(token);

            // Set auth context
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userId, null, authorities(token));
            authentication.setDetails(request);
            SecurityContextHolder.getContext().setAuthentication(authentication);


            SecurityContextHolder.getContext().setAuthentication(authentication);
        }

        // Service-to-service calls (e.g. trip settlement) may act without an admin token.
        String provided = request.getHeader("X-Internal-Secret");
        if (provided != null && !internalSecret.isBlank() && internalSecret.equals(provided)) {
            SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                    "internal", null, List.of(new SimpleGrantedAuthority("ROLE_INTERNAL"))));
        }

        filterChain.doFilter(request, response);
    }

    private List<SimpleGrantedAuthority> authorities(String token) {
        String role = JwtUtils.parseToken(token).get("role", String.class);
        return role == null ? List.of() : List.of(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private String getTokenFromRequest(HttpServletRequest request) {
        String bearer = request.getHeader("Authorization");
        return (bearer != null && bearer.startsWith("Bearer "))
                ? bearer.substring(7)
                : null;
    }
}

