package com.checkout.payment.gateway.validator;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class CardExpiryValidatorTest {

  private final CardExpiryValidator validator = new CardExpiryValidator(
      Clock.fixed(Instant.parse("2030-12-31T23:59:59Z"), ZoneOffset.UTC));

  @ParameterizedTest
  @CsvSource({"12,2030", "1,2031"})
  void acceptsTheCurrentExpiryMonthAndFutureMonths(Integer month, Integer year) {
    assertThatCode(() -> validator.validate(request(month, year))).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @CsvSource(value = {"null,2030", "0,2030", "13,2030", "12,null", "12,10000",
      "11,2030", "12,2029"}, nullValues = "null")
  void rejectsMissingInvalidOrExpiredDates(Integer month, Integer year) {
    assertThatThrownBy(() -> validator.validate(request(month, year)))
        .isInstanceOf(InvalidPaymentException.class);
  }

  private PaymentRequestDto request(Integer month, Integer year) {
    return new PaymentRequestDto("12345678901234", month, year, "GBP", 100L, "012");
  }
}
