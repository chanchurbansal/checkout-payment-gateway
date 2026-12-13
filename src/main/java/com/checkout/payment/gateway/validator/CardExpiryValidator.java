package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.time.Clock;
import java.time.YearMonth;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(2)
class CardExpiryValidator implements AbstractValidator {

  private final Clock clock;

  CardExpiryValidator(Clock clock) {
    this.clock = clock;
  }

  @Override
  public void validate(PaymentRequestDto request) {
    Integer month = request.getExpiryMonth();
    Integer year = request.getExpiryYear();
    if (month == null || month < 1 || month > 12) {
      throw new InvalidPaymentException("expiry_month must be between 1 and 12");
    }
    if (year == null || year < 1 || year > 9999) {
      throw new InvalidPaymentException("expiry_year must be a year between 1 and 9999");
    }
    if (YearMonth.of(year, month).isBefore(YearMonth.now(clock))) {
      throw new InvalidPaymentException("Card expiry has passed");
    }
  }
}
