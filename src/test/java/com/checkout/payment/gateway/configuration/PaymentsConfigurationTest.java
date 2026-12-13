package com.checkout.payment.gateway.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class PaymentsConfigurationTest {

  private final ApplicationContextRunner context =
      new ApplicationContextRunner().withUserConfiguration(ApplicationConfiguration.class);

  @Test
  void bindsTheConfiguredCurrencyList() {
    context.withPropertyValues("payments.supported-currencies=cad,JpY").run(application -> {
      PaymentsConfiguration payments = application.getBean(PaymentsConfiguration.class);
      assertThat(payments.getSupportedCurrencies()).containsExactly("cad", "JpY");
    });
  }
}
