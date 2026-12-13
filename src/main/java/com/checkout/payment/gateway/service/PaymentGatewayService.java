package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.bank.BankRequestDto;
import com.checkout.payment.gateway.bank.BankResponseDto;
import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.exception.PaymentAuthorizationException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.checkout.payment.gateway.validator.PaymentValidator;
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

  public PaymentGatewayService(PaymentsRepository paymentsRepository, BankClient bankClient,
      PaymentValidator validator) {
    this.paymentsRepository = paymentsRepository;
    this.bankClient = bankClient;
    this.validator = validator;
  }

  public PaymentResponseDto getPayment(UUID id) {
    LOG.debug("Looking up payment {}", id);
    return paymentsRepository.get(id).map(Payment::toResponse)
        .orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public PaymentResponseDto processPayment(PaymentRequestDto request) {
    validator.validate(request);
    PaymentCurrency currency = PaymentCurrency.fromString(request.getCurrency());
    UUID id = UUID.randomUUID();
    paymentsRepository.save(new Payment(id, request.getCardTail(), request.getExpiryMonth(),
        request.getExpiryYear(), currency, request.getAmount()));

    LOG.debug("Requesting bank authorization for payment {}", id);
    try {
      BankResponseDto decision = bankClient.authorize(toBankRequest(request, currency));
      PaymentStatus status = decision.isAuthorized() ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
      Payment payment = paymentsRepository.updateStatus(id, status);
      LOG.debug("Stored payment {} with status {}", id, status);
      return payment.toResponse();
    } catch (BankException ex) {
      Payment payment = paymentsRepository.updateStatus(id, PaymentStatus.OUTCOME_UNKNOWN);
      LOG.debug("Bank outcome unknown for payment {}", id);
      throw new PaymentAuthorizationException(payment.toResponse(), ex);
    }
  }

  private BankRequestDto toBankRequest(PaymentRequestDto request, PaymentCurrency currency) {
    String expiry = String.format(Locale.ROOT, "%02d/%04d",
        request.getExpiryMonth(), request.getExpiryYear());
    return new BankRequestDto(
        request.getCardNumber(), expiry, currency.name(), request.getAmount(), request.getCvv());
  }
}
