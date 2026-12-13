package com.checkout.payment.gateway.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import io.swagger.v3.oas.annotations.media.Schema;

public final class PaymentRequestDto {

  @Schema(name = "card_number", description = "Card number as a 14 to 19 digit string",
      example = "222240534320007", accessMode = Schema.AccessMode.WRITE_ONLY,
      requiredMode = Schema.RequiredMode.REQUIRED)
  private final String cardNumber;
  @Schema(name = "expiry_month", minimum = "1", maximum = "12", example = "4",
      requiredMode = Schema.RequiredMode.REQUIRED)
  private final Integer expiryMonth;
  @Schema(name = "expiry_year", description = "Four-digit expiry year", example = "2099",
      requiredMode = Schema.RequiredMode.REQUIRED)
  private final Integer expiryYear;
  @Schema(description = "Case-insensitive ISO 4217 currency code enabled in the gateway configuration",
      example = "GBP", requiredMode = Schema.RequiredMode.REQUIRED)
  private final String currency;
  @Schema(description = "Positive integer amount in minor units", example = "1050", minimum = "1",
      requiredMode = Schema.RequiredMode.REQUIRED)
  private final Long amount;
  @Schema(description = "Card verification code as a 3 or 4 digit string", example = "012",
      accessMode = Schema.AccessMode.WRITE_ONLY, requiredMode = Schema.RequiredMode.REQUIRED)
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

  @JsonProperty(value = "card_number", access = JsonProperty.Access.WRITE_ONLY)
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
