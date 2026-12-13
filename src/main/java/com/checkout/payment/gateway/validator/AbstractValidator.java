package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.model.PaymentRequestDto;

public interface AbstractValidator {

  void validate(PaymentRequestDto request);
}
