package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.UUID;

public final class Payment {

  private final UUID id;
  private final PaymentStatus status;
  private final String cardTail;
  private final int expiryMonth;
  private final int expiryYear;
  private final PaymentCurrency currency;
  private final long amount;

  public Payment(UUID id, String cardTail, int expiryMonth, int expiryYear,
      PaymentCurrency currency, long amount) {
    this(id, PaymentStatus.PENDING, cardTail, expiryMonth, expiryYear, currency, amount);
  }

  private Payment(UUID id, PaymentStatus status, String cardTail, int expiryMonth, int expiryYear,
      PaymentCurrency currency, long amount) {
    this.id = id;
    this.status = status;
    this.cardTail = cardTail;
    this.expiryMonth = expiryMonth;
    this.expiryYear = expiryYear;
    this.currency = currency;
    this.amount = amount;
  }

  public UUID getId() {
    return id;
  }

  public PaymentStatus getStatus() {
    return status;
  }

  public Payment withStatus(PaymentStatus status) {
    return new Payment(id, status, cardTail, expiryMonth, expiryYear, currency, amount);
  }

  public PaymentResponseDto toResponse() {
    return new PaymentResponseDto(id, status, cardTail, expiryMonth, expiryYear, currency, amount);
  }
}
