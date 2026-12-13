package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.model.PaymentResponseDto;
import org.springframework.http.HttpStatus;

public class PaymentAuthorizationException extends RuntimeException {

  private final PaymentResponseDto payment;
  private final HttpStatus status;

  public PaymentAuthorizationException(PaymentResponseDto payment, BankException cause) {
    super(cause.getMessage(), cause);
    this.payment = payment;
    this.status = cause.getStatus();
  }

  public PaymentResponseDto getPayment() {
    return payment;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
