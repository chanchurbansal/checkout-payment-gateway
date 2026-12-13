package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class PaymentValidator {

  private final List<AbstractValidator> validators;

  PaymentValidator(List<AbstractValidator> validators) {
    this.validators = List.copyOf(validators);
  }

  public void validate(PaymentRequestDto request) {
    for (AbstractValidator validator : validators) {
      validator.validate(request);
    }
  }
}
