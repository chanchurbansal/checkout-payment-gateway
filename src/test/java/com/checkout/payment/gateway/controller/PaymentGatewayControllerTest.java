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

import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import io.micrometer.core.instrument.MeterRegistry;
import java.net.SocketTimeoutException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;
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
import org.mockito.ArgumentCaptor;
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

@SpringBootTest(properties = {
    "logging.level.org.springframework.web=DEBUG",
    "payments.supported-currencies=GBP,USD,cAd"
})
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
  private MeterRegistry metrics;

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
  void createsAndRetrievesPaymentExpiringThisMonth(String digit, boolean authorized, String paymentStatus)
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

    UUID id = UUID.fromString(location.substring("/payment/".length()));
    assertThat(id.version()).isEqualTo(4);
    assertPayment(mvc.perform(get(location)).andExpect(status().isOk()), paymentStatus, digit)
        .andExpect(jsonPath("$.id").value(id.toString()));
    mvc.perform(get("/payment/" + id.toString().toUpperCase(Locale.ROOT)))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value(id.toString()));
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
    verify(paymentsRepository, never()).save(any());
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
        Arguments.of("currency", "\"EUR\""),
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
    verify(paymentsRepository, never()).save(any());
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

  @Test
  void logsBankFailureOnceWithoutResponseBody(CapturedOutput output) throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments"))
        .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE).body("PRIVATE_BANK_RESPONSE"));

    submit(VALID_REQUEST).andExpect(status().isServiceUnavailable());

    assertThat(output.getOut()).doesNotContain("PRIVATE_BANK_RESPONSE", "222240534320007");
    var errors = output.getOut().lines().filter(line -> line.contains("\"level\":\"ERROR\"")).toList();
    assertThat(errors).hasSize(1);
    var event = new com.fasterxml.jackson.databind.ObjectMapper().readTree(errors.get(0));
    assertThat(event.path("stack_trace").asText()).contains("BankException",
        "BankClient.authorize", "Caused by: org.springframework.web.client.HttpServerErrorException");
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
    var rejected = metrics.counter("payments.rejected", "reason", "malformed");
    double before = rejected.count();
    String requestId = submit("{\"cvv\":" + sensitiveValue + "}")
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.status").value("Rejected"))
        .andReturn().getResponse().getHeader("X-Request-ID");

    assertThat(rejected.count()).isEqualTo(before + 1);
    assertThat(requestId).isNotBlank();
    assertThat(output.getAll()).doesNotContain(sensitiveValue)
        .contains("\"request_id\":\"" + requestId + "\"", "\"reason\":\"malformed\"");
  }

  @Test
  void documentsWriteOnlyCardFields() throws Exception {
    String schema = "$.components.schemas.PaymentRequestDto.properties";
    mvc.perform(get("/v3/api-docs"))
        .andExpect(status().isOk())
        .andExpect(jsonPath(schema + ".card_number.writeOnly").value(true))
        .andExpect(jsonPath(schema + ".cardNumber").doesNotExist())
        .andExpect(jsonPath(schema + ".cvv.writeOnly").value(true))
        .andExpect(jsonPath(schema + ".expiry_month").exists())
        .andExpect(jsonPath(schema + ".expiry_year").exists())
        .andExpect(jsonPath(schema + ".currency").exists())
        .andExpect(jsonPath(schema + ".amount").exists());
  }

  @ParameterizedTest
  @ValueSource(strings = {"CAD", "cad", "CaD"})
  void normalizesConfiguredCurrencyForTheBankAndPaymentRecord(String currency) throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments"))
        .andExpect(content().json("{\"currency\":\"CAD\"}"))
        .andRespond(authorizedResponse());

    String location = submit(VALID_REQUEST.replace("GBP", currency))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.currency").value("CAD"))
        .andReturn().getResponse().getHeader("Location");
    mvc.perform(get(location)).andExpect(status().isOk())
        .andExpect(jsonPath("$.currency").value("CAD"));
  }

  @Test
  void documentsThePaymentApiResponseSchemas() throws Exception {
    String post = "$.paths['/payment'].post";
    String get = "$.paths['/payment/{id}'].get";
    String jsonSchema = ".content['application/json'].schema['$ref']";

    mvc.perform(get("/v3/api-docs")).andExpect(status().isOk())
        .andExpect(jsonPath(post + ".summary").value("Submit a card payment"))
        .andExpect(jsonPath(post + ".responses['201'].headers.Location").exists())
        .andExpect(jsonPath(post + ".responses['400']" + jsonSchema)
            .value("#/components/schemas/RejectedPayment"))
        .andExpect(jsonPath(post + ".responses['502']" + jsonSchema)
            .value("#/components/schemas/PaymentResponseDto"))
        .andExpect(jsonPath(post + ".responses['503']").exists())
        .andExpect(jsonPath(post + ".responses['504']").exists())
        .andExpect(jsonPath(get + ".responses['200']" + jsonSchema)
            .value("#/components/schemas/PaymentResponseDto"))
        .andExpect(jsonPath(get + ".responses['400']" + jsonSchema)
            .value("#/components/schemas/ErrorResponse"))
        .andExpect(jsonPath(get + ".responses['404']").exists());
  }

  @Test
  void returns404ForUnknownPayment() throws Exception {
    mvc.perform(get("/payment/" + UUID.randomUUID()))
        .andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("PaymentID not found"));
  }

  @ParameterizedTest
  @ValueSource(strings = {
      "invalid",
      "1-1-4-8-1",
      "3f4cb106-17fb-1a18-bbe0-333de48696b9",
      "3f4cb106-17fb-4a18-7be0-333de48696b9"
  })
  void returns400ForIdOutsideUuidV4Format(String id) throws Exception {
    mvc.perform(get("/payment/" + id))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Invalid payment ID"));
  }

  @Test
  void paymentIsPendingBeforeBankResponds() throws Exception {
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

    ExecutorService executor = Executors.newSingleThreadExecutor();
    try {
      Future<ResultActions> submission = executor.submit(() -> submit(VALID_REQUEST));
      assertThat(bankEntered.await(5, TimeUnit.SECONDS)).isTrue();

      ArgumentCaptor<Payment> stored = ArgumentCaptor.forClass(Payment.class);
      verify(paymentsRepository).save(stored.capture());
      String location = "/payment/" + stored.getValue().getId();
      mvc.perform(get(location)).andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("Pending"));

      releaseBank.countDown();
      submission.get(5, TimeUnit.SECONDS).andExpect(status().isCreated())
          .andExpect(header().string("Location", location));
      mvc.perform(get(location)).andExpect(status().isOk())
          .andExpect(jsonPath("$.status").value("Authorized"));
    } finally {
      releaseBank.countDown();
      executor.shutdownNow();
    }
  }

  @Test
  void repeatedSubmissionsCreateIndependentPayments() throws Exception {
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(authorizedResponse());
    bank.expect(requestTo("http://localhost:8080/payments")).andRespond(authorizedResponse());

    String first = submit(VALID_REQUEST).andExpect(status().isCreated())
        .andReturn().getResponse().getHeader("Location");
    String second = submit(VALID_REQUEST).andExpect(status().isCreated())
        .andReturn().getResponse().getHeader("Location");

    assertThat(first).isNotEqualTo(second);
  }

  @Test
  void requestHasCardTailAndSafeLogRepresentation() {
    PaymentRequestDto request = new PaymentRequestDto("222240534320007", 4, 2030, "GBP", 1050L, "012");

    assertThat(request.getCardTail()).isEqualTo("0007");
    assertThat(request.toString()).isEqualTo("PaymentRequestDto");
  }

  private ResponseCreator authorizedResponse() {
    return withSuccess("{\"authorized\":true}", MediaType.APPLICATION_JSON);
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
