package com.checkout.payment.gateway.exception;

import org.springframework.http.HttpStatus;

public class BankException extends RuntimeException {

  private final HttpStatus status;

  public BankException(HttpStatus status, String message) {
    this(status, message, null);
  }

  public BankException(HttpStatus status, String message, Throwable cause) {
    super(message, cause);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
