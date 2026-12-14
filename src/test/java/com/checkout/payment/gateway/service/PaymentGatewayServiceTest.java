package com.checkout.payment.gateway.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.bank.BankRequestDto;
import com.checkout.payment.gateway.bank.BankResponseDto;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.exception.PaymentAuthorizationException;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.checkout.payment.gateway.validator.PaymentValidator;
import com.fasterxml.jackson.databind.node.BooleanNode;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.http.HttpStatus;

class PaymentGatewayServiceTest {

  private final BankClient bank = mock(BankClient.class);
  private final PaymentsRepository repository = mock(PaymentsRepository.class);
  private final PaymentValidator validator = mock(PaymentValidator.class);
  private final SimpleMeterRegistry metrics = new SimpleMeterRegistry();
  private final PaymentGatewayService service =
      new PaymentGatewayService(repository, bank, validator, metrics);
  private final PaymentRequestDto request =
      new PaymentRequestDto("222240534320007", 4, 2030, "CAD", 1050L, "012");

  @ParameterizedTest
  @CsvSource({"true,AUTHORIZED", "false,DECLINED"})
  void validatesAndSavesThePendingPaymentBeforeContactingBank(boolean authorized, PaymentStatus status) {
    when(bank.authorize(any())).thenReturn(new BankResponseDto(BooleanNode.valueOf(authorized)));
    when(repository.updateStatus(any(), any())).thenAnswer(invocation ->
        new Payment(invocation.getArgument(0), "0007", 4, 2030, "CAD", 1050)
            .withStatus(invocation.getArgument(1)));

    PaymentResponseDto response = service.processPayment(request);

    InOrder order = inOrder(validator, repository, bank);
    ArgumentCaptor<Payment> pending = ArgumentCaptor.forClass(Payment.class);
    order.verify(validator).validate(request);
    order.verify(repository).save(pending.capture());
    order.verify(bank).authorize(any(BankRequestDto.class));
    order.verify(repository).updateStatus(pending.getValue().getId(), status);
    assertThat(pending.getValue().getStatus()).isEqualTo(PaymentStatus.PENDING);
    assertThat(response.getId()).isEqualTo(pending.getValue().getId());
    assertThat(response.getStatus()).isEqualTo(status);
    assertThat(metrics.get("payments.processed").tag("status", status.getName()).counter().count())
        .isEqualTo(1);
    assertThat(metrics.get("bank.authorization.duration").timer().count()).isEqualTo(1);
    assertThat(metrics.find("bank.authorization.errors").counter()).isNull();
    assertThat(response.getCurrency()).isEqualTo("CAD");
  }

  @Test
  void validationFailureDoesNotSaveOrSendThePayment() {
    InvalidPaymentException failure = new InvalidPaymentException("Rejected");
    doThrow(failure).when(validator).validate(request);

    assertThatThrownBy(() -> service.processPayment(request)).isSameAs(failure);
    verifyNoInteractions(repository, bank);
  }

  @Test
  void recordsUnknownOutcomeWhenTheBankTimesOut() {
    BankException timeout = new BankException(HttpStatus.GATEWAY_TIMEOUT, "Bank timed out");
    when(bank.authorize(any())).thenThrow(timeout);
    when(repository.updateStatus(any(), any())).thenAnswer(invocation ->
        new Payment(invocation.getArgument(0), "0007", 4, 2030, "CAD", 1050)
            .withStatus(invocation.getArgument(1)));

    assertThatThrownBy(() -> service.processPayment(request)).isInstanceOfSatisfying(
        PaymentAuthorizationException.class, failure -> {
          assertThat(failure.getStatus()).isEqualTo(HttpStatus.GATEWAY_TIMEOUT);
          assertThat(failure.getPayment().getStatus()).isEqualTo(PaymentStatus.OUTCOME_UNKNOWN);
          assertThat(failure.getCause()).isSameAs(timeout);
        });

    assertThat(metrics.get("payments.processed").tag("status", "OutcomeUnknown").counter().count())
        .isEqualTo(1);
    assertThat(metrics.get("bank.authorization.errors").tag("status", "504").counter().count())
        .isEqualTo(1);
    assertThat(metrics.get("bank.authorization.duration").timer().count()).isEqualTo(1);
    InOrder order = inOrder(repository, bank);
    ArgumentCaptor<Payment> pending = ArgumentCaptor.forClass(Payment.class);
    order.verify(repository).save(pending.capture());
    order.verify(bank).authorize(any(BankRequestDto.class));
    order.verify(repository).updateStatus(pending.getValue().getId(), PaymentStatus.OUTCOME_UNKNOWN);
  }

  @Test
  void missingPaymentThrowsPaymentNotFound() {
    assertThatThrownBy(() -> service.getPayment(UUID.randomUUID()))
        .isInstanceOf(PaymentNotFoundException.class);
    verifyNoInteractions(validator, bank);
  }
}
