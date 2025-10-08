package com.example.octoai_apigateway.security.fetch_db;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Mono;

import java.time.OffsetDateTime;

/**
 * Minimal reactive service that checks whether a token exists and is not revoked/expired in the DB.
 * Expected table: tokens(token text primary key, issuer text, expires_at timestamptz, revoked boolean)
 */
public class DatabaseTokenService {
    private final DatabaseClient db;
    private static final Logger logger = LoggerFactory.getLogger(DatabaseTokenService.class);

    public DatabaseTokenService(DatabaseClient db) {
        this.db = db;
    }

    public Mono<Boolean> isTokenValid(String issuer, String token) {
        logger.info("KLALALLA");
        return db.sql("SELECT expires_at, revoked FROM tokens WHERE issuer = $1 AND token = $2")
                .bind(0, issuer)
                .bind(1, token)
                .map(row -> {
                    OffsetDateTime expires = row.get("expires_at", OffsetDateTime.class);
                    Boolean revoked = row.get("revoked", Boolean.class);

                    // Log the retrieved values
                    logger.info("Retrieved expires_at: {} and revoked: {} for token: {}", expires, revoked, token);

                    if (revoked != null && revoked) return false;
                    if (expires != null && expires.isBefore(OffsetDateTime.now())) return false;
                    return true;
                })
                .one()
                .defaultIfEmpty(false);
    }
}
