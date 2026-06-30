package com.yugo.wallet.client;

import com.yugo.common.dto.auth.UserResponse;
import com.yugo.wallet.config.AuthFeignConfig;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.util.UUID;

@FeignClient(name = "yugo-auth", configuration = AuthFeignConfig.class)
public interface AuthServiceClient {

    @GetMapping("/api/v1/users/{userId}")
    UserResponse getUserById(@PathVariable UUID userId);
}
