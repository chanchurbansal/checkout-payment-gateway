package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.UUID;

public final class TokenizedPaymentRequest {

  private final UUID paymentId;
  private final UUID cardToken;
  private final String cardNumberLastFour;
  private final int expiryMonth;
  private final int expiryYear;
  private final PaymentCurrency currency;
  private final long amount;

  public TokenizedPaymentRequest(UUID paymentId, UUID cardToken, String cardNumberLastFour,
      int expiryMonth, int expiryYear, PaymentCurrency currency, long amount) {
    this.paymentId = paymentId;
    this.cardToken = cardToken;
    this.cardNumberLastFour = cardNumberLastFour;
    this.expiryMonth = expiryMonth;
    this.expiryYear = expiryYear;
    this.currency = currency;
    this.amount = amount;
  }

  public UUID getPaymentId() {
    return paymentId;
  }

  @JsonIgnore
  public UUID getCardToken() {
    return cardToken;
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
