package com.checkout.payment.gateway.enums;

public enum PaymentCurrency {
  GBP,
  USD,
  EUR;

  public static PaymentCurrency fromString(String currency) {
    if (currency == null) {
      throw new IllegalArgumentException("Currency is required");
    }
    return valueOf(currency);
  }
}
