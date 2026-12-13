package com.checkout.payment.gateway.validator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.configuration.ApplicationConfiguration;
import com.checkout.payment.gateway.configuration.PaymentsConfiguration;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class TransactionAmountValidatorTest {

  private final TransactionAmountValidator validator =
      new TransactionAmountValidator(new PaymentsConfiguration(List.of("cAd")));

  @ParameterizedTest
  @ValueSource(strings = {"CAD", "cad", "CaD"})
  void acceptsConfiguredCurrencyInAnyCase(String currency) {
    assertThatCode(() -> validator.validate(request(currency, 1L))).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"GBP", "ca", "CAdD", "CÄD", ""})
  void rejectsMissingAndUnconfiguredCurrencies(String currency) {
    assertThatThrownBy(() -> validator.validate(request(currency, 1L)))
        .isInstanceOf(InvalidPaymentException.class).hasMessageContaining("currency");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(longs = {0, -1})
  void rejectsMissingAndNonPositiveAmounts(Long amount) {
    assertThatThrownBy(() -> validator.validate(request("CAD", amount)))
        .isInstanceOf(InvalidPaymentException.class).hasMessageContaining("amount");
  }

  @Test
  void rejectsAnInvalidOrMissingCurrencyConfigurationAtStartup() {
    ApplicationContextRunner context = new ApplicationContextRunner()
        .withUserConfiguration(ApplicationConfiguration.class, TransactionAmountValidator.class);

    context.run(application -> {
      assertThat(application).hasFailed();
      assertThat(application.getStartupFailure())
          .hasRootCauseMessage("At least one payment currency must be configured");
    });
    context.withPropertyValues("payments.supported-currencies=GBP,QQQ")
        .run(application -> assertThat(application).hasFailed());
  }

  private PaymentRequestDto request(String currency, Long amount) {
    return new PaymentRequestDto("12345678901234", 4, 2030, currency, amount, "012");
  }
}
