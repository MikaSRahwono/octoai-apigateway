package com.example.octoai_apigateway.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authentication.ReactiveAuthenticationManager;
import org.springframework.security.authentication.ReactiveAuthenticationManagerResolver;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken; // <-- correct package
import org.springframework.security.oauth2.server.resource.authentication.JwtReactiveAuthenticationManager;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import com.example.octoai_apigateway.security.fetch_db.DatabaseTokenService;
import com.example.octoai_apigateway.security.jwks.MultiIssuerReactiveJwtDecoder;

import java.util.Arrays;

@Configuration
public class SecurityConfig {

    @Bean
    JwtDecoderResolver jwtDecoderResolver(SecuritySettings settings, DatabaseTokenService databaseTokenService) {
        return new JwtDecoderResolver(settings, databaseTokenService);
    }

    // DatabaseTokenService will be created automatically if a DatabaseClient bean is present in the context.
    @Bean
    public DatabaseTokenService databaseTokenService(org.springframework.r2dbc.core.DatabaseClient client) {
        return client == null ? null : new DatabaseTokenService(client);
    }

    @Bean
    MultiIssuerReactiveJwtDecoder multiIssuerDecoder(JwtDecoderResolver resolver) {
        return new MultiIssuerReactiveJwtDecoder(resolver);
    }

    @Bean
    ReactiveAuthenticationManagerResolver<ServerWebExchange> authenticationManagerResolver(
            JwtDecoderResolver decoderResolver
    ) {
        return exchange -> extractBearer(exchange)
                .flatMap(token
                        -> decoderResolver.resolve(token)
                        .map(decoder -> {
                            JwtReactiveAuthenticationManager am = new JwtReactiveAuthenticationManager(decoder);
                            am.setJwtAuthenticationConverter(this::toAuth);
                            return (ReactiveAuthenticationManager) authentication -> am.authenticate(authentication);
                        })
                );
    }

    @Bean
    SecurityWebFilterChain springSecurityFilterChain(
            ServerHttpSecurity http,
            MultiIssuerReactiveJwtDecoder multiIssuerDecoder,
            JsonSecurityHandlers jsonSecurityHandlers
    ) {
        return http
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .authorizeExchange(ex -> ex
                .pathMatchers("/actuator/health").permitAll()
                // .pathMatchers("/_hub/**").permitAll()
                // .pathMatchers("/_agent/**").permitAll()
                .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2
                    .jwt(jwt -> jwt
                        .jwtDecoder(multiIssuerDecoder)
                        .jwtAuthenticationConverter(this::toAuth)
                    )
                // .authenticationEntryPoint(jsonSecurityHandlers)
                // .accessDeniedHandler(jsonSecurityHandlers)
                )
                .build();
    }

    private Mono<String> extractBearer(ServerWebExchange exchange) {
        String auth = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        if (auth != null && auth.startsWith("Bearer ")) {
            return Mono.just(auth.substring(7));
        }
        return Mono.empty();
    }

    private Mono<AbstractAuthenticationToken> toAuth(Jwt jwt) {
        String scope = jwt.getClaimAsString("scope");
        var authorities = (scope == null ? Arrays.<String>asList() : Arrays.asList(scope.split("\\s+")))
                .stream()
                .filter(s -> !s.isBlank())
                .map(s -> new SimpleGrantedAuthority("SCOPE_" + s))
                .toList();

        return Mono.just(new JwtAuthenticationToken(jwt, authorities));
    }
}
