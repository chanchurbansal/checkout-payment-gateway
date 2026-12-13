package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.regex.Pattern;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
class CardDataValidator implements AbstractValidator {

  private static final Pattern CARD_NUMBER = Pattern.compile("[0-9]{14,19}");
  private static final Pattern CVV = Pattern.compile("[0-9]{3,4}");

  @Override
  public void validate(PaymentRequestDto request) {
    if (request.getCardNumber() == null || !CARD_NUMBER.matcher(request.getCardNumber()).matches()) {
      throw new InvalidPaymentException("card_number must contain 14 to 19 digits");
    }
    if (request.getCvv() == null || !CVV.matcher(request.getCvv()).matches()) {
      throw new InvalidPaymentException("cvv must contain 3 or 4 digits");
    }
  }
}
