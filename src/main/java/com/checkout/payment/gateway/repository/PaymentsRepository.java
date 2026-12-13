package com.checkout.payment.gateway.repository;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.IdempotencyConflictException;
import com.checkout.payment.gateway.model.Payment;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.springframework.stereotype.Repository;

@Repository
public class PaymentsRepository {

  private final Map<UUID, Payment> payments = new HashMap<>();
  private final Map<String, IdempotencyEntry> keyedPayments = new HashMap<>();

  public synchronized Reservation reserve(String key, String fingerprint,
      Runnable validateExpiry, Supplier<Payment> newPayment) {
    IdempotencyEntry entry = key == null ? null : keyedPayments.get(key);
    if (entry != null) {
      if (!entry.fingerprint().equals(fingerprint)) {
        throw new IdempotencyConflictException();
      }
      Payment existing = payments.get(entry.paymentId());
      if (existing.getStatus() != PaymentStatus.NOT_SENT) {
        return new Reservation(existing, false);
      }

      validateExpiry.run();
      Payment retry = existing.withStatus(PaymentStatus.PROCESSING, null);
      payments.put(retry.getId(), retry);
      return new Reservation(retry, true);
    }

    validateExpiry.run();
    Payment payment = newPayment.get();
    payments.put(payment.getId(), payment);
    if (key != null) {
      keyedPayments.put(key, new IdempotencyEntry(payment.getId(), fingerprint));
    }
    return new Reservation(payment, true);
  }

  public synchronized void complete(Payment payment) {
    payments.put(payment.getId(), payment);
  }

  public synchronized Optional<Payment> get(UUID id) {
    return Optional.ofNullable(payments.get(id));
  }

  public record Reservation(Payment payment, boolean bankCallRequired) {
  }

  private record IdempotencyEntry(UUID paymentId, String fingerprint) {
  }
}
