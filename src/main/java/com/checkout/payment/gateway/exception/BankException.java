package com.checkout.payment.gateway.exception;

import org.springframework.http.HttpStatus;

public class BankException extends RuntimeException {

  private final HttpStatus status;
  private final boolean notSent;

  public BankException(HttpStatus status, String message) {
    this(status, message, false);
  }

  public BankException(HttpStatus status, String message, boolean notSent) {
    super(message);
    this.status = status;
    this.notSent = notSent;
  }

  public HttpStatus getStatus() {
    return status;
  }

  public boolean isNotSent() {
    return notSent;
  }
}
