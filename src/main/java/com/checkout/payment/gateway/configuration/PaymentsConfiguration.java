package com.checkout.payment.gateway.configuration;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payments")
public class PaymentsConfiguration {

  private final List<String> supportedCurrencies;

  public PaymentsConfiguration(List<String> supportedCurrencies) {
    this.supportedCurrencies = supportedCurrencies == null ? List.of() : List.copyOf(supportedCurrencies);
  }

  public List<String> getSupportedCurrencies() {
    return supportedCurrencies;
  }
}
