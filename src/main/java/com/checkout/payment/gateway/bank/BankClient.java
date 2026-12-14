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
        throw unexpectedResponse(null);
      }

      BankResponseDto decision = objectMapper.readValue(response.getBody(), BankResponseDto.class);
      if (decision == null) {
        throw unexpectedResponse(null);
      }
      return decision;
    } catch (RestClientResponseException ex) {
      if (ex.getStatusCode() == HttpStatus.SERVICE_UNAVAILABLE) {
        throw unavailable(ex);
      }
      throw unexpectedResponse(ex);
    } catch (ResourceAccessException ex) {
      if (ex.contains(SocketTimeoutException.class)) {
        throw new BankException(HttpStatus.GATEWAY_TIMEOUT, "Acquiring bank timed out", ex);
      }
      throw unavailable(ex);
    } catch (RestClientException | JsonProcessingException ex) {
      throw unexpectedResponse(ex);
    }
  }

  private BankException unavailable(Throwable cause) {
    return new BankException(HttpStatus.SERVICE_UNAVAILABLE, "Acquiring bank unavailable", cause);
  }

  private BankException unexpectedResponse(Throwable cause) {
    return new BankException(HttpStatus.BAD_GATEWAY, "Unexpected response from acquiring bank", cause);
  }
}
