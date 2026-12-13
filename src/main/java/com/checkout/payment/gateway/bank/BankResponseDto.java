package com.checkout.payment.gateway.bank;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.JsonNode;

@JsonIgnoreProperties(ignoreUnknown = true)
public final class BankResponseDto {

  private final boolean authorized;

  @JsonCreator
  public BankResponseDto(@JsonProperty("authorized") JsonNode authorized) {
    if (authorized == null || !authorized.isBoolean()) {
      throw new IllegalArgumentException("Bank decision must be a boolean");
    }
    this.authorized = authorized.booleanValue();
  }

  public boolean isAuthorized() {
    return authorized;
  }
}
