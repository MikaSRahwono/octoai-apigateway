package com.example.octoai_apigateway.security;

import com.nimbusds.jwt.SignedJWT;

import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.util.Assert;

import reactor.core.publisher.Mono;
import reactor.core.publisher.Flux;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import com.example.octoai_apigateway.security.fetch_db.DatabaseReactiveJwtDecoder;
import com.example.octoai_apigateway.security.fetch_db.DatabaseTokenService;
import com.nimbusds.jose.jwk.JWK;
import com.nimbusds.jose.jwk.JWKMatcher;
import com.nimbusds.jose.jwk.JWKSelector;
import com.nimbusds.jose.jwk.source.RemoteJWKSet;
import com.nimbusds.jose.proc.SecurityContext;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class JwtDecoderResolver {

    private static final Logger logger = LoggerFactory.getLogger(JwtDecoderResolver.class);

    private final Map<String, ReactiveJwtDecoder> cache = new ConcurrentHashMap<>();
    private final SecuritySettings settings;
    private final DatabaseTokenService dbService;

    public JwtDecoderResolver(SecuritySettings settings, DatabaseTokenService dbService) {
        this.settings = settings;
        this.dbService = dbService;
    }

    public Mono<ReactiveJwtDecoder> resolve(String token) {
        return Mono.fromCallable(() -> {
            try {
                logger.info("Resolving decoder for token: {}", token);
                SignedJWT parsed = SignedJWT.parse(token);
                String iss = parsed.getJWTClaimsSet().getIssuer();
                logger.info("Extracted issuer: {}", iss);
                Assert.notNull(iss, "iss claim missing");
                return cache.computeIfAbsent(iss, this::createDecoderForIssuer);
            } catch (Exception e) {
                logger.error("Error resolving decoder for token: {}", token, e);
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid JWT format", e);
            }
        });
    }

    private ReactiveJwtDecoder createDecoderForIssuer(String iss) {
        var issuer = settings.getIssuers().stream()
                .filter(i -> i.iss().equals(iss))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Untrusted issuer: " + iss));

        // If issuer configured to use DB validation, return a decoder that checks DB.
        try {
            String mode = issuer.validationMode();
            if (mode != null && mode.equalsIgnoreCase("db")) {
                return new DatabaseReactiveJwtDecoder(issuer.iss(), dbService, issuer.audiences());
            }
        } catch (NoSuchMethodError | Exception e) {
            // If record accessor not present or something else, fall back to jwks
        }

        URL jwksUrl;
        try {
            jwksUrl = new URL(issuer.jwksUri());
        } catch (MalformedURLException e) {
            throw new IllegalArgumentException("Invalid JWKS URL for issuer: " + iss, e);
        }

        NimbusReactiveJwtDecoder.JwkSourceReactiveJwtDecoderBuilder builder
                = NimbusReactiveJwtDecoder.withJwkSource(signedJwt -> {
                    // Always fetch current JWKS, then select by token header (kid, alg, etc.)
                    RemoteJWKSet<SecurityContext> remoteJwkSet = new RemoteJWKSet<>(jwksUrl);
                    JWKMatcher matcher = JWKMatcher.forJWSHeader(signedJwt.getHeader());
                    JWKSelector selector = new JWKSelector(matcher);
                    try {
                        List<JWK> matches = remoteJwkSet.get(selector, null);
                        return Flux.fromIterable(matches);
                    } catch (Exception e) {
                        return Flux.error(e);
                    }
                });

        NimbusReactiveJwtDecoder decoder = builder.build();

        var defaultValidators = JwtValidators.createDefaultWithIssuer(issuer.iss());

        // Audience validator: require at least one overlap between jwt.aud and configured audiences
        OAuth2TokenValidator<Jwt> audienceValidator = jwt -> {
            List<String> tokenAud = jwt.getAudience();
            List<String> allowed = issuer.audiences();
            boolean ok = tokenAud != null && allowed != null && tokenAud.stream().anyMatch(allowed::contains);
            if (ok) {
                return OAuth2TokenValidatorResult.success();
            }
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "JWT audience not allowed for issuer " + issuer.iss(), null));
        };

        decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(defaultValidators, audienceValidator));
        return decoder;
    }
}
