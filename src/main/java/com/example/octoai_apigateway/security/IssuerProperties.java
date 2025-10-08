package com.example.octoai_apigateway.security;

import java.util.List;

public record IssuerProperties(
        String iss,
        String jwksUri,
        List<String> audiences,
        List<String> allowedAlgs,
        String validationMode
        ) {

    // Return configured validationMode or default to "jwks"
    public String validationMode() {
        return (validationMode == null || validationMode.isBlank()) ? "jwks" : validationMode;
    }

}
