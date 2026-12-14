package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.bank.BankRequestDto;
import com.checkout.payment.gateway.bank.BankResponseDto;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.exception.PaymentAuthorizationException;
import com.checkout.payment.gateway.exception.PaymentNotFoundException;
import com.checkout.payment.gateway.metrics.MetricsBinder;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.checkout.payment.gateway.validator.PaymentValidator;
import io.micrometer.core.instrument.MeterRegistry;
import java.util.Locale;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final BankClient bankClient;
  private final PaymentValidator validator;
  private final MeterRegistry metrics;

  public PaymentGatewayService(PaymentsRepository paymentsRepository, BankClient bankClient,
      PaymentValidator validator, MeterRegistry metrics) {
    this.paymentsRepository = paymentsRepository;
    this.bankClient = bankClient;
    this.validator = validator;
    this.metrics = metrics;
  }

  public PaymentResponseDto getPayment(UUID id) {
    LOG.atDebug().addKeyValue("payment_id", id).log("Looking up payment");
    return paymentsRepository.get(id).map(Payment::toResponse)
        .orElseThrow(PaymentNotFoundException::new);
  }

  public PaymentResponseDto processPayment(PaymentRequestDto request) {
    validator.validate(request);
    String currency = request.getCurrency().toUpperCase(Locale.ROOT);
    UUID id = UUID.randomUUID();
    paymentsRepository.save(new Payment(id, request.getCardTail(), request.getExpiryMonth(),
        request.getExpiryYear(), currency, request.getAmount()));

    BankRequestDto bankRequest = toBankRequest(request, currency);
    try {
      BankResponseDto decision = metrics.timer(MetricsBinder.BANK_DURATION)
          .record(() -> bankClient.authorize(bankRequest));
      PaymentStatus status = decision.isAuthorized() ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
      Payment payment = paymentsRepository.updateStatus(id, status);
      recordOutcome(id, status, null);
      return payment.toResponse();
    } catch (BankException ex) {
      Payment payment = paymentsRepository.updateStatus(id, PaymentStatus.OUTCOME_UNKNOWN);
      recordOutcome(id, PaymentStatus.OUTCOME_UNKNOWN, ex);
      throw new PaymentAuthorizationException(payment.toResponse(), ex);
    }
  }

  private void recordOutcome(UUID id, PaymentStatus status, BankException failure) {
    metrics.counter(MetricsBinder.PROCESSED, "status", status.getName()).increment();
    var event = failure == null ? LOG.atInfo() : LOG.atError();
    if (failure != null) {
      int code = failure.getStatus().value();
      metrics.counter(MetricsBinder.BANK_ERRORS, "status", Integer.toString(code)).increment();
      event.setCause(failure).addKeyValue("gateway_status", code);
    }
    event.addKeyValue("payment_id", id).addKeyValue("payment_status", status.getName())
        .log("Payment authorization completed");
  }

  private BankRequestDto toBankRequest(PaymentRequestDto request, String currency) {
    String expiry = String.format(Locale.ROOT, "%02d/%04d",
        request.getExpiryMonth(), request.getExpiryYear());
    return new BankRequestDto(
        request.getCardNumber(), expiry, currency, request.getAmount(), request.getCvv());
  }
}
