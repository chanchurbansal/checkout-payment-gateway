package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.UUID;
import org.springframework.http.HttpStatus;

public final class Payment {

  private final UUID id;
  private final PaymentStatus status;
  private final String cardTail;
  private final int expiryMonth;
  private final int expiryYear;
  private final PaymentCurrency currency;
  private final long amount;
  private final HttpStatus bankFailureStatus;

  public Payment(UUID id, String cardTail, int expiryMonth, int expiryYear,
      PaymentCurrency currency, long amount) {
    this(id, PaymentStatus.PROCESSING, cardTail, expiryMonth, expiryYear, currency, amount, null);
  }

  private Payment(UUID id, PaymentStatus status, String cardTail, int expiryMonth, int expiryYear,
      PaymentCurrency currency, long amount, HttpStatus bankFailureStatus) {
    this.id = id;
    this.status = status;
    this.cardTail = cardTail;
    this.expiryMonth = expiryMonth;
    this.expiryYear = expiryYear;
    this.currency = currency;
    this.amount = amount;
    this.bankFailureStatus = bankFailureStatus;
  }

  public UUID getId() {
    return id;
  }

  public PaymentStatus getStatus() {
    return status;
  }

  public HttpStatus getBankFailureStatus() {
    return bankFailureStatus;
  }

  public Payment withStatus(PaymentStatus status, HttpStatus bankFailureStatus) {
    return new Payment(id, status, cardTail, expiryMonth, expiryYear, currency, amount,
        bankFailureStatus);
  }

  public PaymentResponse toResponse() {
    return new PaymentResponse(id, status, cardTail, expiryMonth, expiryYear, currency, amount);
  }
}
