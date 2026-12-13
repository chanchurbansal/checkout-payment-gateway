package com.checkout.payment.gateway.bank;

import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.model.PaymentRequest;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.ConnectException;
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

  public boolean authorize(PaymentRequest request) {
    String expiry = String.format(Locale.ROOT, "%02d/%04d",
        request.getExpiryMonth(), request.getExpiryYear());
    BankRequest bankRequest = new BankRequest(
        request.getCardNumber(), expiry, request.getCurrency(), request.getAmount(), request.getCvv());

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
      if (ex.contains(ConnectException.class)) {
        throw new BankException(HttpStatus.SERVICE_UNAVAILABLE, "Could not connect to acquiring bank",
            true);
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

  private static final class BankRequest {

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

    private BankRequest(String cardNumber, String expiryDate, String currency, long amount,
        String cvv) {
      this.cardNumber = cardNumber;
      this.expiryDate = expiryDate;
      this.currency = currency;
      this.amount = amount;
      this.cvv = cvv;
    }
  }
}
