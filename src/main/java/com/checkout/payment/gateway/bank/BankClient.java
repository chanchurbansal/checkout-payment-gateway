package com.checkout.payment.gateway.bank;

import com.checkout.payment.gateway.exception.BankException;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.SocketTimeoutException;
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

  public BankResponseDto authorize(BankRequestDto request) {
    try {
      ResponseEntity<String> response =
          restTemplate.postForEntity("/payments", request, String.class);
      if (response.getStatusCode() != HttpStatus.OK || response.getBody() == null) {
        throw unexpectedResponse();
      }

      BankResponseDto decision = objectMapper.readValue(response.getBody(), BankResponseDto.class);
      if (decision == null) {
        throw unexpectedResponse();
      }
      return decision;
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
}
