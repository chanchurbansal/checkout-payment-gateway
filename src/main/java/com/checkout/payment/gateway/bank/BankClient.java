package com.checkout.payment.gateway.bank;

import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.SocketTimeoutException;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

@Component
public class BankClient {

  private final RestTemplate restTemplate;
  private final ObjectMapper objectMapper;

  public BankClient(RestTemplate restTemplate, ObjectMapper objectMapper) {
    this.restTemplate = restTemplate;
    this.objectMapper = objectMapper;
  }

  public boolean authorize(PostPaymentRequest request) {
    String expiry = String.format(Locale.ROOT, "%02d/%04d",
        request.expiryMonth(), request.expiryYear());
    BankRequest bankRequest = new BankRequest(
        request.cardNumber(), expiry, request.currency(), request.amount(), request.cvv());

    try {
      ResponseEntity<String> response =
          restTemplate.postForEntity("/payments", bankRequest, String.class);
      if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
        throw unexpectedResponse();
      }

      JsonNode body = objectMapper.readTree(response.getBody());
      JsonNode authorized = body.path("authorized");
      if (!authorized.isBoolean()) {
        throw unexpectedResponse();
      }
      return authorized.booleanValue();
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode() == HttpStatus.SERVICE_UNAVAILABLE) {
        throw unavailable();
      }
      throw unexpectedResponse();
    } catch (ResourceAccessException ex) {
      if (ex.contains(SocketTimeoutException.class)) {
        throw new BankException(HttpStatus.GATEWAY_TIMEOUT, "Acquiring bank timed out");
      }
      throw unavailable();
    } catch (RestClientException | JsonProcessingException ex) {
      throw unexpectedResponse();
    }
  }

  private BankException unavailable() {
    return new BankException(HttpStatus.SERVICE_UNAVAILABLE, "Acquiring bank unavailable");
  }

  private BankException unexpectedResponse() {
    return new BankException(HttpStatus.BAD_GATEWAY, "Unexpected response from acquiring bank");
  }

  private record BankRequest(
      @JsonProperty("card_number") String cardNumber,
      @JsonProperty("expiry_date") String expiryDate,
      String currency,
      long amount,
      String cvv) {

    @Override
    public String toString() {
      return "BankRequest";
    }
  }
}
