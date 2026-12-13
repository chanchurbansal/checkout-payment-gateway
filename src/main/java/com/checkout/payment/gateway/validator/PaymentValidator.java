package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.model.PaymentRequestDto;
import org.springframework.stereotype.Component;

@Component
public class PaymentValidator {

  private final ValidateCardData cardData;
  private final ValidateCardExpiry cardExpiry;
  private final ValidationTransactionAmount transactionAmount;

  PaymentValidator(ValidateCardData cardData, ValidateCardExpiry cardExpiry,
      ValidationTransactionAmount transactionAmount) {
    this.cardData = cardData;
    this.cardExpiry = cardExpiry;
    this.transactionAmount = transactionAmount;
  }

  public void validate(PaymentRequestDto request) {
    cardData.validate(request);
    cardExpiry.validate(request);
    transactionAmount.validate(request);
  }
}
