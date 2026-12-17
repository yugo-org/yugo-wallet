package com.yugo.wallet.config;

import com.yugo.wallet.security.InternalApiFilter;
import com.yugo.wallet.security.JwtAuthenticationFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthFilter;
    private final InternalApiFilter internalApiFilter;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/v1/webhook/**").permitAll()
                        .requestMatchers("/swagger-ui/**", "/v3/api-docs/**", "/v3/api-docs").permitAll()
                        .requestMatchers("/api/v1/wallet/holds/settle").permitAll()  // guarded by InternalApiFilter
                        // Passenger self-service; must stay above the admin wildcard.
                        .requestMatchers("/api/v1/wallets/balance", "/api/v1/wallets/topup",
                                "/api/v1/wallets/transactions/user", "/api/v1/wallets/transactions/user/**").authenticated()
                        .requestMatchers("/api/v1/wallets", "/api/v1/wallets/**").hasAnyRole("ADMIN", "INTERNAL")
                        .requestMatchers("/api/v1/ledger", "/api/v1/ledger/**")
                                .hasAnyRole("ADMIN", "ORG_OWNER", "OPERATOR", "CONDUCTOR", "DRIVER", "INTERNAL")
                        .anyRequest().permitAll()
                )
                .addFilterBefore(internalApiFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
