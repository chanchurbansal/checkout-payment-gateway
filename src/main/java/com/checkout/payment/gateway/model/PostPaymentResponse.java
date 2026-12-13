package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import java.util.UUID;

public final class PostPaymentResponse {

  private final UUID id;
  private final PaymentStatus status;
  private final String cardNumberLastFour;
  private final int expiryMonth;
  private final int expiryYear;
  private final PaymentCurrency currency;
  private final long amount;

  public PostPaymentResponse(UUID id, PaymentStatus status, String cardNumberLastFour,
      int expiryMonth, int expiryYear, PaymentCurrency currency, long amount) {
    this.id = id;
    this.status = status;
    this.cardNumberLastFour = cardNumberLastFour;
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

  public String getCardNumberLastFour() {
    return cardNumberLastFour;
  }

  public int getExpiryMonth() {
    return expiryMonth;
  }

  public int getExpiryYear() {
    return expiryYear;
  }

  public PaymentCurrency getCurrency() {
    return currency;
  }

  public long getAmount() {
    return amount;
  }
}
