package com.yugo.wallet;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class YugoWalletApplication {

    public static void main(String[] args) {
        SpringApplication application = new SpringApplication(YugoWalletApplication.class);
        application.addInitializers(new DotEnvInitializer());
        application.run(args);
    }

}
