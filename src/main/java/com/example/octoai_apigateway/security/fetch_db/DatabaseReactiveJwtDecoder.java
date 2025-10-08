package com.example.octoai_apigateway.security.fetch_db;

import com.nimbusds.jwt.SignedJWT;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtException;
import reactor.core.publisher.Mono;

import java.text.ParseException;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A ReactiveJwtDecoder that parses the JWT using Nimbus to extract claims (including audience)
 * and then defers validity decision to the DatabaseTokenService (presence, expiry, revocation).
 * NOTE: This implementation does not verify signatures. Use with care.
 */
public class DatabaseReactiveJwtDecoder implements ReactiveJwtDecoder {

    private final String issuer;
    private final DatabaseTokenService dbService;
    private final List<String> allowedAudiences;

    public DatabaseReactiveJwtDecoder(String issuer, DatabaseTokenService dbService, List<String> allowedAudiences) {
        this.issuer = issuer;
        this.dbService = dbService;
        this.allowedAudiences = allowedAudiences;
    }

    @Override
    public Mono<Jwt> decode(String token) {
        try {
            System.out.println("Decoding token: " + token);
            SignedJWT signed = SignedJWT.parse(token);
            var claims = signed.getJWTClaimsSet();

            // Audience check
            if (allowedAudiences != null && !allowedAudiences.isEmpty()) {
                var tokenAud = claims.getAudience();
                System.out.println("Token audiences: " + tokenAud);
                boolean ok = tokenAud != null && tokenAud.stream().anyMatch(allowedAudiences::contains);
                if (!ok) {
                    System.out.println("JWT audience not allowed");
                    return Mono.error(new JwtException("JWT audience not allowed"));
                }
            }

            // Build Jwt object with extracted claims
            Map<String, Object> headers = new HashMap<>(signed.getHeader().toJSONObject());
            Map<String, Object> body = new HashMap<>(claims.getClaims());

            // Convert time claims to Instant (Spring Security expects Instant for exp/iat/nbf)
            if (claims.getExpirationTime() != null) {
                Instant exp = claims.getExpirationTime().toInstant();
                System.out.println("Token expiration time (exp): " + exp);
                body.put("exp", exp);
            }
            if (claims.getIssueTime() != null) {
                Instant iat = claims.getIssueTime().toInstant();
                System.out.println("Token issue time (iat): " + iat);
                body.put("iat", iat);
            }
            if (claims.getNotBeforeTime() != null) {
                Instant nbf = claims.getNotBeforeTime().toInstant();
                System.out.println("Token not-before time (nbf): " + nbf);
                body.put("nbf", nbf);
            }

            Jwt jwt = Jwt.withTokenValue(token)
                    .headers(h -> h.putAll(headers))
                    .claims(c -> c.putAll(body))
                    .build();

            return dbService.isTokenValid(issuer, token)
                    .flatMap(valid -> {
                        if (valid) {
                            System.out.println("Token is valid according to DB");
                            return Mono.just(jwt);
                        } else {
                            System.out.println("Token is not valid according to DB");
                            return Mono.error(new JwtException("Token not valid according to DB"));
                        }
                    });
        } catch (ParseException e) {
            System.out.println("Invalid token format: " + e.getMessage());
            return Mono.error(new JwtException("Invalid token format", e));
        }
    }
}
