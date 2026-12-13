package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public final class PaymentRequestDto {

  @Schema(name = "card_number", accessMode = Schema.AccessMode.WRITE_ONLY)
  private final String cardNumber;
  @Schema(name = "expiry_month")
  private final Integer expiryMonth;
  @Schema(name = "expiry_year")
  private final Integer expiryYear;
  private final String currency;
  private final Long amount;
  @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
  private final String cvv;

  @JsonCreator
  public PaymentRequestDto(
      @JsonProperty(value = "card_number", access = JsonProperty.Access.WRITE_ONLY) String cardNumber,
      @JsonProperty("expiry_month") Integer expiryMonth,
      @JsonProperty("expiry_year") Integer expiryYear,
      @JsonProperty("currency") String currency,
      @JsonProperty("amount") Long amount,
      @JsonProperty(value = "cvv", access = JsonProperty.Access.WRITE_ONLY) String cvv) {
    this.cardNumber = cardNumber;
    this.expiryMonth = expiryMonth;
    this.expiryYear = expiryYear;
    this.currency = currency;
    this.amount = amount;
    this.cvv = cvv;
  }

  public String getCardNumber() {
    return cardNumber;
  }

  public Integer getExpiryMonth() {
    return expiryMonth;
  }

  public Integer getExpiryYear() {
    return expiryYear;
  }

  public String getCurrency() {
    return currency;
  }

  public Long getAmount() {
    return amount;
  }

  public String getCvv() {
    return cvv;
  }

  @JsonIgnore
  public String getCardTail() {
    return cardNumber == null || cardNumber.length() < 4
        ? null : cardNumber.substring(cardNumber.length() - 4);
  }

  @Override
  public String toString() {
    return "PaymentRequestDto";
  }
}
