package com.checkout.payment.gateway.ingress;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public final class PostPaymentRequest {

  @Schema(name = "card_number", accessMode = Schema.AccessMode.WRITE_ONLY)
  private String cardNumber;
  @Schema(name = "expiry_month")
  private final Integer expiryMonth;
  @Schema(name = "expiry_year")
  private final Integer expiryYear;
  private final String currency;
  private final Long amount;
  @Schema(accessMode = Schema.AccessMode.WRITE_ONLY)
  private String cvv;

  @JsonCreator
  public PostPaymentRequest(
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

  String getCardNumber() {
    return cardNumber;
  }

  Integer getExpiryMonth() {
    return expiryMonth;
  }

  Integer getExpiryYear() {
    return expiryYear;
  }

  String getCurrency() {
    return currency;
  }

  Long getAmount() {
    return amount;
  }

  String getCvv() {
    return cvv;
  }

  void clearCardData() {
    cardNumber = null;
    cvv = null;
  }
}
