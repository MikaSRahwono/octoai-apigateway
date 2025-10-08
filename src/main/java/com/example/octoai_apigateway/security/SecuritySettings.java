package com.example.octoai_apigateway.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import java.util.List;

@ConfigurationProperties(prefix = "security")
public class SecuritySettings {
  private List<IssuerProperties> issuers;
  public List<IssuerProperties> getIssuers() { return issuers; }
  public void setIssuers(List<IssuerProperties> issuers) { this.issuers = issuers; }
}
