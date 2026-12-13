package com.checkout.payment.gateway.configuration;

import java.util.Currency;
import java.util.List;
import java.util.Set;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "payments")
public class PaymentsConfiguration {

  private final Set<String> supportedCurrencies;

  public PaymentsConfiguration(List<String> supportedCurrencies) {
    if (supportedCurrencies == null || supportedCurrencies.isEmpty()) {
      throw new IllegalArgumentException("At least one payment currency must be configured");
    }
    supportedCurrencies.forEach(Currency::getInstance);
    this.supportedCurrencies = Set.copyOf(supportedCurrencies);
  }

  public boolean supportsCurrency(String currency) {
    return currency != null && supportedCurrencies.contains(currency);
  }
}
