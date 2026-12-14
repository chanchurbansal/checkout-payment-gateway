package com.checkout.payment.gateway.metrics;

import com.checkout.payment.gateway.enums.PaymentStatus;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.binder.MeterBinder;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class MetricsBinder implements MeterBinder {

  public static final String PROCESSED = "payments.processed";
  public static final String REJECTED = "payments.rejected";
  public static final String BANK_DURATION = "bank.authorization.duration";
  public static final String BANK_ERRORS = "bank.authorization.errors";

  @Override
  public void bindTo(MeterRegistry registry) {
    for (PaymentStatus status : List.of(PaymentStatus.AUTHORIZED, PaymentStatus.DECLINED,
        PaymentStatus.OUTCOME_UNKNOWN)) {
      registry.counter(PROCESSED, "status", status.getName());
    }
    for (String reason : List.of("validation", "malformed")) {
      registry.counter(REJECTED, "reason", reason);
    }
    for (String code : List.of("502", "503", "504")) {
      registry.counter(BANK_ERRORS, "status", code);
    }
    registry.timer(BANK_DURATION);
  }
}
