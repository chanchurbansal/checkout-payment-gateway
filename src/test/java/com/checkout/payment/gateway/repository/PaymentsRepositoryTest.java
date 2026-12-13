package com.checkout.payment.gateway.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class PaymentsRepositoryTest {

  private final PaymentsRepository repository = new PaymentsRepository();

  @Test
  void updatesOnlyTheRequestedPaymentAndKeepsItsDetails() {
    UUID id = UUID.randomUUID();
    UUID otherId = UUID.randomUUID();
    Payment pending = new Payment(id, "0007", 4, 2030, "CAD", 1050);
    repository.save(pending);
    repository.save(new Payment(otherId, "0008", 5, 2031, "GBP", 2000));

    Payment updated = repository.updateStatus(id, PaymentStatus.AUTHORIZED);

    assertThat(pending.getStatus()).isEqualTo(PaymentStatus.PENDING);
    assertThat(repository.get(id)).containsSame(updated);
    assertThat(repository.get(otherId)).get().extracting(Payment::getStatus)
        .isEqualTo(PaymentStatus.PENDING);
    PaymentResponseDto response = updated.toResponse();
    assertThat(response.getId()).isEqualTo(id);
    assertThat(response.getStatus()).isEqualTo(PaymentStatus.AUTHORIZED);
    assertThat(response.getCardNumberLastFour()).isEqualTo("0007");
    assertThat(response.getExpiryMonth()).isEqualTo(4);
    assertThat(response.getExpiryYear()).isEqualTo(2030);
    assertThat(response.getCurrency()).isEqualTo("CAD");
    assertThat(response.getAmount()).isEqualTo(1050);
  }

  @Test
  void doesNotCreatePaymentWhenUpdatingUnknownId() {
    UUID id = UUID.randomUUID();
    assertThat(repository.updateStatus(id, PaymentStatus.DECLINED)).isNull();
    assertThat(repository.get(id)).isEmpty();
  }
}
