package com.yugo.wallet.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "khalti")
public class WalletProperties {
    private String baseUrl;
    private String secretKey;
    private String callbackUrl;
}