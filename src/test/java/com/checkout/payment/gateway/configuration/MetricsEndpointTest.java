package com.checkout.payment.gateway.configuration;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalManagementPort;
import org.springframework.http.HttpStatus;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "management.server.port=0")
class MetricsEndpointTest {

  @Test
  void registersZeroValuesBeforeAnyPayments(@Autowired MeterRegistry registry) {
    for (String status : List.of("Authorized", "Declined", "OutcomeUnknown")) {
      assertThat(registry.get("payments.processed").tag("status", status).counter().count()).isZero();
    }
    for (String reason : List.of("validation", "malformed")) {
      assertThat(registry.get("payments.rejected").tag("reason", reason).counter().count()).isZero();
    }
    for (String code : List.of("502", "503", "504")) {
      assertThat(registry.get("bank.authorization.errors").tag("status", code).counter().count())
          .isZero();
    }
    var timer = registry.get("bank.authorization.duration").timer();
    assertThat(timer.count()).isZero();
    assertThat(timer.totalTime(TimeUnit.SECONDS)).isZero();
  }

  @Test
  void exposesMetricsOnlyOnManagementPort(@Autowired TestRestTemplate client,
      @LocalManagementPort int port) {
    assertThat(client.getForEntity("/actuator/metrics", String.class).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    String url = "http://127.0.0.1:" + port + "/actuator/metrics";
    assertThat(client.getForObject(url, String.class)).contains("http.server.requests",
        "payments.processed", "payments.rejected", "bank.authorization.duration",
        "bank.authorization.errors");
  }
}
