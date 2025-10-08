package com.example.octoai_apigateway.security.jwks;

import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

import com.example.octoai_apigateway.security.JwtDecoderResolver;

import reactor.core.publisher.Mono;

/**
 * A ReactiveJwtDecoder that delegates to a per-issuer decoder chosen from the token itself.
 */
public class MultiIssuerReactiveJwtDecoder implements ReactiveJwtDecoder {

  private final JwtDecoderResolver resolver;

  public MultiIssuerReactiveJwtDecoder(JwtDecoderResolver resolver) {
    this.resolver = resolver;
  }

  @Override
  public Mono<Jwt> decode(String token) {
    // Choose decoder based on token's iss (and kid internally) and then decode
    return resolver.resolve(token).flatMap(dec -> dec.decode(token));
  }
}
