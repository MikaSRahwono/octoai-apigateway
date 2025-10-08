package com.example.octoai_apigateway.security;

import com.example.octoai_apigateway.error.ApiError;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.OffsetDateTime;

@Component
public class JsonSecurityHandlers implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException ex) {
        ApiError body = new ApiError();
        body.setTimestamp(OffsetDateTime.now());
        body.setStatus(HttpStatus.UNAUTHORIZED.value());
        body.setError(HttpStatus.UNAUTHORIZED.getReasonPhrase());
        body.setCode("UNAUTHENTICATED");
        body.setMessage(ex.getMessage());
        body.setPath(exchange.getRequest().getPath().value());
        body.setRequestId(exchange.getRequest().getId());

        var resp = exchange.getResponse();
        resp.setStatusCode(HttpStatus.UNAUTHORIZED);
        resp.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        var buffer = resp.bufferFactory().wrap(toJsonBytes(body));
        return resp.writeWith(Mono.just(buffer));
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException ex) {
        ApiError body = new ApiError();
        body.setTimestamp(OffsetDateTime.now());
        body.setStatus(HttpStatus.FORBIDDEN.value());
        body.setError(HttpStatus.FORBIDDEN.getReasonPhrase());
        body.setCode("ACCESS_DENIED");
        body.setMessage(ex.getMessage());
        body.setPath(exchange.getRequest().getPath().value());
        body.setRequestId(exchange.getRequest().getId());

        var resp = exchange.getResponse();
        resp.setStatusCode(HttpStatus.FORBIDDEN);
        resp.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        var buffer = resp.bufferFactory().wrap(toJsonBytes(body));
        return resp.writeWith(Mono.just(buffer));
    }

    private byte[] toJsonBytes(ApiError error) {
        String json = "{"
                + "\"timestamp\":\"" + error.getTimestamp().toString() + "\","
                + "\"status\":" + error.getStatus() + ","
                + "\"error\":\"" + escape(error.getError()) + "\","
                + "\"code\":\"" + (error.getCode() == null ? "" : escape(error.getCode())) + "\","
                + "\"message\":\"" + (error.getMessage() == null ? "" : escape(error.getMessage())) + "\","
                + "\"path\":\"" + (error.getPath() == null ? "" : escape(error.getPath())) + "\","
                + "\"requestId\":\"" + (error.getRequestId() == null ? "" : escape(error.getRequestId())) + "\""
                + "}";
        return json.getBytes(java.nio.charset.StandardCharsets.UTF_8);
    }

    private String escape(String s) {
        return s.replace("\\", "\\\\").replace("\"", "\\\"");
    }
}
