package com.yugo.wallet.client;

import com.yugo.wallet.dto.HoldTokenRequest;
import com.yugo.wallet.dto.HoldTokenResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

@FeignClient(name = "yugo-token", url = "${external.services.token.url}")
public interface TokenServiceClient {

    @PostMapping("/api/token/hold/generate")
    HoldTokenResponse generateHoldToken(@RequestBody HoldTokenRequest request);
}
