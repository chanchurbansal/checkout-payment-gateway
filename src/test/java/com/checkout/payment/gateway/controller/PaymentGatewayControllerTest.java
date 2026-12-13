package com.checkout.payment.gateway.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.checkout.payment.gateway.model.PaymentRequest;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.net.ConnectException;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.client.RestTemplate;

@SpringBootTest(properties = "logging.level.org.springframework.web=DEBUG")
@AutoConfigureMockMvc
@ExtendWith(OutputCaptureExtension.class)
class PaymentGatewayControllerTest {

  private static final String VALID_REQUEST = """
      {
        "card_number": "222240534320007",
        "expiry_month": 4,
        "expiry_year": 2030,
        "currency": "GBP",
        "amount": 1050,
        "cvv": "012"
      }
      """;

  @Autowired
  private MockMvc mvc;

  @Autowired
  private RestTemplate restTemplate;

  @SpyBean
  private PaymentsRepository paymentsRepository;

  private MockRestServiceServer bank;

  @BeforeEach
  void setUp() {
    bank = MockRestServiceServer.bindTo(restTemplate).build();
  }

  @AfterEach
  void verifyBankRequests() {
    bank.verify();
  }

  @ParameterizedTest
  @CsvSource({"7, true, Authorized", "8, false, Declined"})
  void createsAndRetrievesPayment(String digit, boolean authorized, String paymentStatus)
      throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments"))
        .andExpect(method(HttpMethod.POST))
        .andExpect(content().json("""
            {
              "card_number": "22224053432000%s",
              "expiry_date": "04/2030",
              "currency": "GBP",
              "amount": 1050,
              "cvv": "012"
            }
            """.formatted(digit), true))
        .andRespond(withSuccess("""
            {"authorized": %s, "authorization_code": "%s"}
            """.formatted(authorized, authorized ? "simulator-code" : ""), MediaType.APPLICATION_JSON));

    String location = assertPayment(submit(VALID_REQUEST.replace("0007", "000" + digit))
        .andExpect(status().isCreated())
        .andExpect(header().exists("Location")), paymentStatus, digit)
        .andReturn().getResponse().getHeader("Location");

    String id = UUID.fromString(location.substring("/payment/".length())).toString();
    assertPayment(mvc.perform(get(location)).andExpect(status().isOk()), paymentStatus, digit)
        .andExpect(jsonPath("$.id").value(id));
  }

  @ParameterizedTest
  @MethodSource("invalidRequests")
  void rejectsInvalidPaymentBeforeCallingBank(String field, String invalidValue) throws Exception {
    String property = "\"" + field + "\": ";
    String request = VALID_REQUEST.replaceFirst(property + "[^,\\n]+", property + invalidValue);

    submit(request)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andExpect(header().doesNotExist("Location"));
  }

  static Stream<Arguments> invalidRequests() {
    return Stream.of(
        Arguments.of("card_number", "null"),
        Arguments.of("card_number", "\"1234567890123\""),
        Arguments.of("card_number", "\"12345678901234567890\""),
        Arguments.of("card_number", "\"22224053432000X\""),
        Arguments.of("card_number", "222240534320007"),
        Arguments.of("expiry_month", "null"),
        Arguments.of("expiry_month", "0"),
        Arguments.of("expiry_month", "13"),
        Arguments.of("expiry_month", "3"),
        Arguments.of("expiry_year", "null"),
        Arguments.of("expiry_year", "2029"),
        Arguments.of("currency", "null"),
        Arguments.of("currency", "\"CAD\""),
        Arguments.of("amount", "null"),
        Arguments.of("amount", "0"),
        Arguments.of("amount", "-1"),
        Arguments.of("amount", "10.5"),
        Arguments.of("amount", "\"1050\""),
        Arguments.of("amount", "9223372036854775808"),
        Arguments.of("cvv", "null"),
        Arguments.of("cvv", "\"12\""),
        Arguments.of("cvv", "\"12345\""),
        Arguments.of("cvv", "\"01x\""),
        Arguments.of("cvv", "123"));
  }

  @ParameterizedTest
  @ValueSource(strings = {"{", "{}", "null", "{\"cvv\": \"123\"} {}"})
  void rejectsMalformedOrIncompleteRequest(String body) throws Exception {
    submit(body)
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));
    verify(paymentsRepository, never()).reserve(any(), any(), any(), any());
  }

  @ParameterizedTest
  @MethodSource("bankFailures")
  void bankFailuresLeaveAnOutcomeUnknownPayment(ResponseCreator response, int expectedStatus)
      throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(response);

    String location = submit(VALID_REQUEST)
        .andExpect(status().is(expectedStatus))
        .andExpect(jsonPath("$.status").value("OutcomeUnknown"))
        .andReturn().getResponse().getHeader("Location");

    mvc.perform(get(location)).andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("OutcomeUnknown"))
        .andExpect(jsonPath("$.cardNumberLastFour").value("0007"))
        .andExpect(jsonPath("$.cvv").doesNotExist());
  }

  static Stream<Arguments> bankFailures() {
    return Stream.of(
        Arguments.of(withStatus(HttpStatus.SERVICE_UNAVAILABLE), 503),
        Arguments.of(withStatus(HttpStatus.BAD_REQUEST), 502),
        Arguments.of(withStatus(HttpStatus.CREATED), 502),
        Arguments.of(withSuccess("{}", MediaType.APPLICATION_JSON), 502),
        Arguments.of(withSuccess("{\"authorized\":\"false\"}", MediaType.APPLICATION_JSON), 502),
        Arguments.of(withSuccess("invalid json", MediaType.APPLICATION_JSON), 502),
        Arguments.of(withSuccess(" ", MediaType.APPLICATION_JSON), 502),
        Arguments.of((ResponseCreator) request -> { throw new SocketTimeoutException(); }, 504));
  }

  @Test
  void malformedPaymentDoesNotLogInputAtDebugLevel(CapturedOutput output) throws Exception {
    String sensitiveValue = "MALFORMED_PAYMENT_VALUE";
    submit("{\"cvv\":" + sensitiveValue + "}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));

    assertThat(output.getAll()).doesNotContain(sensitiveValue);
  }

  @Test
  void documentsWriteOnlyCardFields() throws Exception {
    String schema = "$.components.schemas.PaymentRequest.properties";
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(schema + ".card_number.writeOnly").value(true))
        .andExpect(jsonPath(schema + ".cvv.writeOnly").value(true))
        .andExpect(jsonPath(schema + ".expiry_month").exists())
        .andExpect(jsonPath(schema + ".expiry_year").exists())
        .andExpect(jsonPath(schema + ".currency").exists())
        .andExpect(jsonPath(schema + ".amount").exists());
  }

  @Test
  void returns404ForUnknownPayment() throws Exception {
    mvc.perform(get("/payment/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("PaymentID not found"));
  }

  @Test
  void returns400ForMalformedId() throws Exception {
    mvc.perform(get("/payment/invalid"))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Invalid payment ID"));
  }

  @Test
  void overlappingRequestsShareOneBankCall() throws Exception {
    CountDownLatch bankEntered = new CountDownLatch(1);
    CountDownLatch releaseBank = new CountDownLatch(1);
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(request -> {
      bankEntered.countDown();
      try {
        assertThat(releaseBank.await(5, TimeUnit.SECONDS)).isTrue();
      } catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new AssertionError(ex);
      }
      return authorizedResponse().createResponse(request);
    });

    String key = UUID.randomUUID().toString();
    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<ResultActions> first = executor.submit(() -> submit(VALID_REQUEST, key));
      assertThat(bankEntered.await(5, TimeUnit.SECONDS)).isTrue();
      String location = submit(VALID_REQUEST, key)
          .andExpect(status().isAccepted())
          .andExpect(jsonPath("$.status").value("Processing"))
          .andReturn().getResponse().getHeader("Location");
      mvc.perform(get(location)).andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("Processing"));

      releaseBank.countDown();
      first.get(5, TimeUnit.SECONDS).andExpect(status().isCreated())
          .andExpect(header().string("Location", location));
      submit(VALID_REQUEST, key).andExpect(status().isCreated())
          .andExpect(header().string("Location", location))
          .andExpect(jsonPath("$.status").value("Authorized"));
    } finally {
      releaseBank.countDown();
      executor.shutdownNow();
    }
  }

  @Test
  void timeoutReplayReusesPaymentIdWithoutCallingBankAgain() throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(request -> {
      throw new SocketTimeoutException();
    });

    String key = UUID.randomUUID().toString();
    String location = submit(VALID_REQUEST, key).andExpect(status().isGatewayTimeout())
        .andExpect(jsonPath("$.status").value("OutcomeUnknown"))
        .andReturn().getResponse().getHeader("Location");
    submit(VALID_REQUEST, key).andExpect(status().isGatewayTimeout())
        .andExpect(header().string("Location", location))
        .andExpect(jsonPath("$.status").value("OutcomeUnknown"));
    mvc.perform(get(location)).andExpect(status().isOk())
        .andExpect(jsonPath("$.status").value("OutcomeUnknown"));
  }

  @Test
  void connectionRefusalCanBeRetriedWithTheSameId() throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(request -> {
      throw new ConnectException();
    });
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(authorizedResponse());

    String key = UUID.randomUUID().toString();
    String location = submit(VALID_REQUEST, key).andExpect(status().isServiceUnavailable())
        .andExpect(jsonPath("$.status").value("NotSent"))
        .andReturn().getResponse().getHeader("Location");
    submit(VALID_REQUEST, key).andExpect(status().isCreated())
        .andExpect(header().string("Location", location))
        .andExpect(jsonPath("$.status").value("Authorized"));
  }

  @Test
  void reuseWithDifferentCardNumberOrAmountConflicts() throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(authorizedResponse());
    String key = UUID.randomUUID().toString();
    submit(VALID_REQUEST, key).andExpect(status().isCreated());

    submit(VALID_REQUEST.replace("222240534320007", "322240534320007"), key)
        .andExpect(status().isConflict());
    submit(VALID_REQUEST.replace("1050", "1060"), key)
        .andExpect(status().isConflict());
  }

  @Test
  void invalidIdempotencyKeyIsRejectedBeforeCallingBank() throws Exception {
    submit(VALID_REQUEST, "contains spaces")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"));
    verify(paymentsRepository, never()).reserve(any(), any(), any(), any());
  }

  @Test
  void expiredRequestDoesNotReserveItsIdempotencyKey() throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(authorizedResponse());
    String key = UUID.randomUUID().toString();
    submit(VALID_REQUEST.replace("2030", "2029"), key).andExpect(status().isBadRequest());
    submit(VALID_REQUEST, key).andExpect(status().isCreated());
  }

  @Test
  void requestHasCardTailAndSafeLogRepresentation() {
    PaymentRequest request = new PaymentRequest("222240534320007", 4, 2030, "GBP", 1050L, "012");

    assertThat(request.getCardTail()).isEqualTo("0007");
    assertThat(request.toString()).isEqualTo("PaymentRequest");
  }

  private ResponseCreator authorizedResponse() {
    return withSuccess("{\"authorized\":true}", MediaType.APPLICATION_JSON);
  }

  private ResultActions submit(String body, String key) throws Exception {
    return mvc.perform(post("/payment").header("Idempotency-Key", key)
        .contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private ResultActions submit(String body) throws Exception {
    return mvc.perform(post("/payment").contentType(MediaType.APPLICATION_JSON).content(body));
  }

  private ResultActions assertPayment(ResultActions result, String paymentStatus, String digit)
      throws Exception {
    return result.andExpect(jsonPath("$.status").value(paymentStatus))
        .andExpect(jsonPath("$.cardNumberLastFour").value("000" + digit))
        .andExpect(jsonPath("$.expiryMonth").value(4))
        .andExpect(jsonPath("$.expiryYear").value(2030))
        .andExpect(jsonPath("$.currency").value("GBP"))
        .andExpect(jsonPath("$.amount").value(1050))
        .andExpect(jsonPath("$.card_number").doesNotExist())
        .andExpect(jsonPath("$.cardNumber").doesNotExist())
        .andExpect(jsonPath("$.cvv").doesNotExist())
        .andExpect(jsonPath("$.authorization_code").doesNotExist());
  }

  @TestConfiguration
  static class FixedClockConfiguration {

    @Bean
    @Primary
    Clock fixedClock() {
      return Clock.fixed(Instant.parse("2030-04-30T12:00:00Z"), ZoneOffset.UTC);
    }
  }
}
