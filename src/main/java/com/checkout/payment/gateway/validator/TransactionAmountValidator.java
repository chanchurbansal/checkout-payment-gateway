package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.configuration.PaymentsConfiguration;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(3)
class TransactionAmountValidator implements AbstractValidator {

  private final PaymentsConfiguration paymentsConfiguration;

  TransactionAmountValidator(PaymentsConfiguration paymentsConfiguration) {
    this.paymentsConfiguration = paymentsConfiguration;
  }

  @Override
  public void validate(PaymentRequestDto request) {
    if (!paymentsConfiguration.supportsCurrency(request.getCurrency())) {
      throw new InvalidPaymentException("currency must be a supported currency code");
    }
    if (request.getAmount() == null || request.getAmount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
  }
}
