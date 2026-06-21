package com.yugo.wallet.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Component
@RequiredArgsConstructor
public class InternalApiFilter extends OncePerRequestFilter {

    private static final String HEADER = "X-Internal-Secret";
    private static final List<String> INTERNAL_PATHS = List.of(
            "/api/v1/wallet/holds/settle"
    );
    private static final AntPathMatcher MATCHER = new AntPathMatcher();

    @Value("${internal.api.secret}")
    private String internalSecret;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        boolean isInternal = INTERNAL_PATHS.stream()
                .anyMatch(p -> MATCHER.match(p, request.getServletPath()));

        if (isInternal) {
            String provided = request.getHeader(HEADER);
            if (!internalSecret.equals(provided)) {
                response.setStatus(HttpStatus.FORBIDDEN.value());
                response.getWriter().write("Forbidden");
                return;
            }
        }

        chain.doFilter(request, response);
    }
}
