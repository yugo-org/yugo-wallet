package com.yugo.wallet.utils;

import com.yugo.wallet.config.WalletProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.Base64;

@Component
@RequiredArgsConstructor
public class SignatureVerifier {

    private final WalletProperties properties;

    public boolean isValid(String payload, String receivedSignature) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(properties.getSecretKey().getBytes(), "HmacSHA256"));
            byte[] digest = mac.doFinal(payload.getBytes());
            String expectedSignature = Base64.getEncoder().encodeToString(digest);
            return expectedSignature.equals(receivedSignature);
        } catch (Exception e) {
            return false;
        }
    }
}
