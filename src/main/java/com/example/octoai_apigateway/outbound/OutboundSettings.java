package com.example.octoai_apigateway.outbound;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

@ConfigurationProperties(prefix = "gateway.outbound")
public class OutboundSettings {
  private String defaultApiKeyHeader = "X-API-KEY";
  private Map<String, String> apiKeys;

  public String getDefaultApiKeyHeader() { return defaultApiKeyHeader; }
  public void setDefaultApiKeyHeader(String h) { this.defaultApiKeyHeader = h; }

  public Map<String, String> getApiKeys() { return apiKeys; }
  public void setApiKeys(Map<String, String> apiKeys) { this.apiKeys = apiKeys; }
}
