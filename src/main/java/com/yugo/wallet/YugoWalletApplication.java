package com.yugo.wallet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.ComponentScan;

@ComponentScan(basePackages = {"com.yugo.wallet", "com.yugo.common"})
@SpringBootApplication(
        exclude = {
                org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration.class,
                org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration.class
        }
)
public class YugoWalletApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(YugoWalletApplication.class);
        application.addInitializers(new DotEnvInitializer());
        application.run(args);
    }

}
