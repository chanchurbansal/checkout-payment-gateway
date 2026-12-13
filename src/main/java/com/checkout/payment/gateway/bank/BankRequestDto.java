package com.checkout.payment.gateway.bank;

import com.fasterxml.jackson.annotation.JsonProperty;

public final class BankRequestDto {

  @JsonProperty("card_number")
  private final String cardNumber;
  @JsonProperty("expiry_date")
  private final String expiryDate;
  @JsonProperty
  private final String currency;
  @JsonProperty
  private final long amount;
  @JsonProperty
  private final String cvv;

  public BankRequestDto(String cardNumber, String expiryDate, String currency, long amount,
      String cvv) {
    this.cardNumber = cardNumber;
    this.expiryDate = expiryDate;
    this.currency = currency;
    this.amount = amount;
    this.cvv = cvv;
  }
}
