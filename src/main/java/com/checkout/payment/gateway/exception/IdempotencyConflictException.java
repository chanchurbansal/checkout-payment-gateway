package com.checkout.payment.gateway.exception;

public class IdempotencyConflictException extends RuntimeException {

  public IdempotencyConflictException() {
    super("Idempotency-Key is already associated with a different payment request");
  }
}
