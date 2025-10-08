package com.example.octoai_apigateway.outbound;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

@Component
public class OutboundAuthGatewayFilterFactory
    extends AbstractGatewayFilterFactory<OutboundAuthGatewayFilterFactory.Config> {

  private static final Logger log = LoggerFactory.getLogger(OutboundAuthGatewayFilterFactory.class);

  public enum Mode { API_KEY, FORWARD_JWT }

  public static class Config {
    private Mode mode;
    private String apiKeyHeader; // optional override
    private String apiKeyRef;    // key in settings.apiKeys

    public Mode getMode() { return mode; }
    public void setMode(Mode mode) { this.mode = mode; }
    public String getApiKeyHeader() { return apiKeyHeader; }
    public void setApiKeyHeader(String apiKeyHeader) { this.apiKeyHeader = apiKeyHeader; }
    public String getApiKeyRef() { return apiKeyRef; }
    public void setApiKeyRef(String apiKeyRef) { this.apiKeyRef = apiKeyRef; }
  }

  private final OutboundSettings settings;

  public OutboundAuthGatewayFilterFactory(OutboundSettings settings) {
    super(Config.class);
    this.settings = settings;
  }

  @Override
  public GatewayFilter apply(Config cfg) {
    return (exchange, chain) -> {
      var req = exchange.getRequest();
      var mut = req.mutate();

      if (cfg.getMode() == Mode.API_KEY) {
        // Decide header name
        String headerName = StringUtils.hasText(cfg.getApiKeyHeader())
            ? cfg.getApiKeyHeader()
            : settings.getDefaultApiKeyHeader();

        // Resolve API key value from config
        String keyRef = cfg.getApiKeyRef();
        String apiKey = (keyRef != null && settings.getApiKeys() != null)
            ? settings.getApiKeys().get(keyRef)
            : null;

        if (!StringUtils.hasText(apiKey)) {
          log.info("OutboundAuth: API key for ref '{}' not configured, skipping injection", keyRef);
          return chain.filter(exchange); // no-op if not configured (or you can fail)
        }

        // Remove any incoming client Authorization before calling externals (safety)
        mut.headers(h -> {
          h.remove(HttpHeaders.AUTHORIZATION);
          h.set(headerName, apiKey);
        });

        System.out.println("OutboundAuth: Injected API key header");

      } else if (cfg.getMode() == Mode.FORWARD_JWT) {
        // Forward the inbound Authorization header as-is (your explicit requirement)
        String auth = req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);
        mut.headers(h -> {
          h.remove(HttpHeaders.AUTHORIZATION);
          if (StringUtils.hasText(auth)) {
            h.set(HttpHeaders.AUTHORIZATION, auth);
          }
        });
        log.info("OutboundAuth: Forwarding JWT Authorization header present={}", StringUtils.hasText(req.getHeaders().getFirst(HttpHeaders.AUTHORIZATION)));
      }

      return chain.filter(exchange.mutate().request(mut.build()).build());
    };
  }
}
