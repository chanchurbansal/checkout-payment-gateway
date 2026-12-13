package com.checkout.payment.gateway.validator;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CardDataValidatorTest {

  private final CardDataValidator validator = new CardDataValidator();

  @ParameterizedTest
  @CsvSource({"12345678901234, 012", "1234567890123456789, 0001"})
  void acceptsBothLengthBoundaries(String cardNumber, String cvv) {
    assertThatCode(() -> validator.validate(request(cardNumber, cvv))).doesNotThrowAnyException();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"1234567890123", "12345678901234567890", "1234567890123a"})
  void rejectsInvalidCardNumbers(String cardNumber) {
    assertThatThrownBy(() -> validator.validate(request(cardNumber, "012")))
        .isInstanceOf(InvalidPaymentException.class).hasMessageContaining("card_number");
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"01", "01234", "01a"})
  void rejectsInvalidVerificationCodes(String cvv) {
    assertThatThrownBy(() -> validator.validate(request("12345678901234", cvv)))
        .isInstanceOf(InvalidPaymentException.class).hasMessageContaining("cvv");
  }

  private PaymentRequestDto request(String cardNumber, String cvv) {
    return new PaymentRequestDto(cardNumber, 4, 2030, "GBP", 100L, cvv);
  }
}
