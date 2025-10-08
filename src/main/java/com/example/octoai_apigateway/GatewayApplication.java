package com.example.octoai_apigateway;

import com.example.octoai_apigateway.outbound.OutboundSettings;
import com.example.octoai_apigateway.security.SecuritySettings;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication
@EnableConfigurationProperties({ SecuritySettings.class, OutboundSettings.class })
public class GatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayApplication.class, args);
    }
}
