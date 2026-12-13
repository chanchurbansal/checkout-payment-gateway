package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
class ValidationTransactionAmount {

  private static final Set<PaymentCurrency> SUPPORTED_CURRENCIES =
      Set.of(PaymentCurrency.GBP, PaymentCurrency.USD, PaymentCurrency.EUR);

  void validate(PaymentRequestDto request) {
    if (!isSupportedCurrency(request.getCurrency())) {
      throw new InvalidPaymentException("currency must be GBP, USD, or EUR");
    }
    if (request.getAmount() == null || request.getAmount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
  }

  private boolean isSupportedCurrency(String currency) {
    try {
      return SUPPORTED_CURRENCIES.contains(PaymentCurrency.fromString(currency));
    } catch (IllegalArgumentException ex) {
      return false;
    }
  }
}
