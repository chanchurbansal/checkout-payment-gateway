package com.checkout.payment.gateway.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.checkout.payment.gateway.configuration.BankConfiguration;
import com.checkout.payment.gateway.exception.BankException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestTemplate;

class BankClientTest {

  private static final String BANK_URL = "http://bank.test:9090";
  private static final BankRequestDto REQUEST =
      new BankRequestDto("222240534320007", "04/2030", "CAD", 1050, "012");

  private final RestTemplate restTemplate =
      new BankConfiguration().restTemplate(new RestTemplateBuilder(), BANK_URL);
  private final MockRestServiceServer bank = MockRestServiceServer.bindTo(restTemplate).build();
  private final BankClient client = new BankClient(restTemplate, new ObjectMapper());

  @AfterEach
  void verifyBankCall() {
    bank.verify();
  }

  @ParameterizedTest
  @ValueSource(booleans = {true, false})
  void usesConfiguredBankUrlAndReadsTheDecision(boolean authorized) {
    bank.expect(requestTo(BANK_URL + "/payments"))
        .andRespond(withSuccess(
            "{\"authorized\":" + authorized + ",\"authorization_code\":\"example\"}",
            MediaType.APPLICATION_JSON));

    assertThat(client.authorize(REQUEST).isAuthorized()).isEqualTo(authorized);
  }

  @ParameterizedTest
  @MethodSource("bankFailures")
  void mapsBankFailuresToTheGatewayStatus(ResponseCreator response, HttpStatus expected) {
    bank.expect(requestTo(BANK_URL + "/payments")).andRespond(response);

    assertThatThrownBy(() -> client.authorize(REQUEST)).isInstanceOfSatisfying(
        BankException.class, ex -> assertThat(ex.getStatus()).isEqualTo(expected));
  }

  static Stream<Arguments> bankFailures() {
    return Stream.of(
        Arguments.of(withStatus(HttpStatus.SERVICE_UNAVAILABLE), HttpStatus.SERVICE_UNAVAILABLE),
        Arguments.of(withStatus(HttpStatus.INTERNAL_SERVER_ERROR), HttpStatus.BAD_GATEWAY),
        Arguments.of(withSuccess("null", MediaType.APPLICATION_JSON), HttpStatus.BAD_GATEWAY),
        Arguments.of(withSuccess("{\"authorized\":\"true\"}", MediaType.APPLICATION_JSON),
            HttpStatus.BAD_GATEWAY),
        Arguments.of((ResponseCreator) request -> { throw new SocketTimeoutException(); },
            HttpStatus.GATEWAY_TIMEOUT),
        Arguments.of((ResponseCreator) request -> { throw new ConnectException(); },
            HttpStatus.SERVICE_UNAVAILABLE));
  }
}
