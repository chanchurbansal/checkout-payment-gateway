package com.checkout.payment.gateway.model;

import com.checkout.payment.gateway.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.UUID;

public final class PaymentResponseDto {

  @Schema(description = "Payment UUID v4", example = "3f4cb106-17fb-4a18-bbe0-333de48696b9")
  private final UUID id;
  @Schema(description = "Current payment status", example = "Authorized",
      allowableValues = {"Authorized", "Declined", "Pending", "OutcomeUnknown"})
  private final PaymentStatus status;
  @Schema(description = "Last four card digits as a string", example = "0007")
  private final String cardNumberLastFour;
  private final int expiryMonth;
  private final int expiryYear;
  private final String currency;
  @Schema(description = "Amount in minor units", example = "1050")
  private final long amount;

  public PaymentResponseDto(UUID id, PaymentStatus status, String cardNumberLastFour,
      int expiryMonth, int expiryYear, String currency, long amount) {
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

  public String getCurrency() {
    return currency;
  }

  public long getAmount() {
    return amount;
  }
}
