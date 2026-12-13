package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.model.TokenizedPaymentRequest;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private final PaymentsRepository paymentsRepository;
  private final BankClient bankClient;

  public PaymentGatewayService(PaymentsRepository paymentsRepository, BankClient bankClient) {
    this.paymentsRepository = paymentsRepository;
    this.bankClient = bankClient;
  }

  public PostPaymentResponse getPaymentById(UUID id) {
    LOG.debug("Looking up payment {}", id);
    return paymentsRepository.get(id).orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public PostPaymentResponse processPayment(TokenizedPaymentRequest request) {
    LOG.debug("Requesting bank authorization for payment {}", request.getPaymentId());
    PaymentStatus status = bankClient.authorize(request)
        ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
    PostPaymentResponse payment = new PostPaymentResponse(request.getPaymentId(), status,
        request.getCardNumberLastFour(), request.getExpiryMonth(), request.getExpiryYear(),
        request.getCurrency(), request.getAmount());
    paymentsRepository.add(payment);
    LOG.debug("Stored payment {} with status {}", payment.getId(), status);
    return payment;
  }
}
