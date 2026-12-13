package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequest;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
class PaymentValidator {

  private static final Set<PaymentCurrency> SUPPORTED_CURRENCIES =
      Set.of(PaymentCurrency.GBP, PaymentCurrency.USD, PaymentCurrency.EUR);
  private static final Pattern CARD_NUMBER = Pattern.compile("[0-9]{14,19}");
  private static final Pattern CVV = Pattern.compile("[0-9]{3,4}");
  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[!-~]{1,128}");

  private final Clock clock;

  PaymentValidator(Clock clock) {
    this.clock = clock;
  }

  PaymentCurrency validate(PaymentRequest request, String idempotencyKey) {
    if (request.getCardNumber() == null || !CARD_NUMBER.matcher(request.getCardNumber()).matches()) {
      throw new InvalidPaymentException("card_number must contain 14 to 19 digits");
    }

    Integer month = request.getExpiryMonth();
    Integer year = request.getExpiryYear();
    if (month == null || month < 1 || month > 12) {
      throw new InvalidPaymentException("expiry_month must be between 1 and 12");
    }
    if (year == null || year < 1 || year > 9999) {
      throw new InvalidPaymentException("expiry_year must be a year between 1 and 9999");
    }
    PaymentCurrency currency = SUPPORTED_CURRENCIES.stream()
        .filter(value -> value.name().equals(request.getCurrency()))
        .findFirst()
        .orElseThrow(() -> new InvalidPaymentException("currency must be GBP, USD, or EUR"));
    if (request.getAmount() == null || request.getAmount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
    if (request.getCvv() == null || !CVV.matcher(request.getCvv()).matches()) {
      throw new InvalidPaymentException("cvv must contain 3 or 4 digits");
    }
    if (idempotencyKey != null && !IDEMPOTENCY_KEY.matcher(idempotencyKey).matches()) {
      throw new InvalidPaymentException("Idempotency-Key must contain 1 to 128 visible ASCII characters");
    }
    return currency;
  }

  void validateExpiry(PaymentRequest request) {
    if (YearMonth.of(request.getExpiryYear(), request.getExpiryMonth())
        .isBefore(YearMonth.now(clock))) {
      throw new InvalidPaymentException("Card expiry has passed");
    }
  }
}
