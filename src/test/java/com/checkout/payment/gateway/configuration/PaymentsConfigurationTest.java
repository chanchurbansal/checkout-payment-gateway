package com.checkout.payment.gateway.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class PaymentsConfigurationTest {

  private final ApplicationContextRunner context =
      new ApplicationContextRunner().withUserConfiguration(ApplicationConfiguration.class);

  @Test
  void bindsTheConfiguredCurrencyList() {
    context.withPropertyValues("payments.supported-currencies=CAD,JPY").run(application -> {
      PaymentsConfiguration payments = application.getBean(PaymentsConfiguration.class);
      assertThat(payments.supportsCurrency("CAD")).isTrue();
      assertThat(payments.supportsCurrency("JPY")).isTrue();
      assertThat(payments.supportsCurrency("GBP")).isFalse();
    });
  }

  @Test
  void failsStartupWhenTheListIsMissing() {
    context.run(application -> assertThat(application).hasFailed());
  }

  @Test
  void failsStartupWhenTheListContainsAnInvalidCode() {
    context.withPropertyValues("payments.supported-currencies=GBP,INVALID")
        .run(application -> assertThat(application).hasFailed());
  }
}
