package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.BankException;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequest;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import com.checkout.payment.gateway.repository.PaymentsRepository.Reservation;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private static final String FINGERPRINT_ALGORITHM = "HmacSHA256";

  private final PaymentsRepository paymentsRepository;
  private final BankClient bankClient;
  private final PaymentValidator validator;
  private final SecretKeySpec fingerprintKey;

  public PaymentGatewayService(PaymentsRepository paymentsRepository, BankClient bankClient,
      PaymentValidator validator) {
    this.paymentsRepository = paymentsRepository;
    this.bankClient = bankClient;
    this.validator = validator;
    byte[] key = new byte[32];
    new SecureRandom().nextBytes(key);
    this.fingerprintKey = new SecretKeySpec(key, FINGERPRINT_ALGORITHM);
  }

  public PaymentResponse getPaymentById(UUID id) {
    LOG.debug("Looking up payment {}", id);
    return paymentsRepository.get(id).map(Payment::toResponse)
        .orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public Payment processPayment(PaymentRequest request, String idempotencyKey) {
    PaymentCurrency currency = validator.validate(request, idempotencyKey);
    String fingerprint = idempotencyKey == null ? null : fingerprint(request, idempotencyKey);
    Reservation reservation = paymentsRepository.reserve(idempotencyKey, fingerprint,
        () -> validator.validateExpiry(request),
        () -> new Payment(UUID.randomUUID(), request.getCardTail(), request.getExpiryMonth(),
            request.getExpiryYear(), currency, request.getAmount()));

    if (!reservation.bankCallRequired()) {
      return reservation.payment();
    }
    return submitToBank(reservation.payment(), request);
  }

  private Payment submitToBank(Payment payment, PaymentRequest request) {
    LOG.debug("Requesting bank authorization for payment {}", payment.getId());
    Payment result;
    try {
      PaymentStatus status = bankClient.authorize(request)
          ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
      result = payment.withStatus(status, null);
    } catch (BankException ex) {
      PaymentStatus status = ex.isNotSent() ? PaymentStatus.NOT_SENT : PaymentStatus.OUTCOME_UNKNOWN;
      result = payment.withStatus(status, ex.getStatus());
    } catch (RuntimeException ex) {
      paymentsRepository.complete(
          payment.withStatus(PaymentStatus.OUTCOME_UNKNOWN, HttpStatus.BAD_GATEWAY));
      throw ex;
    }
    paymentsRepository.complete(result);
    LOG.debug("Stored payment {} with status {}", result.getId(), result.getStatus());
    return result;
  }

  private String fingerprint(PaymentRequest request, String idempotencyKey) {
    try {
      Mac mac = Mac.getInstance(FINGERPRINT_ALGORITHM);
      mac.init(fingerprintKey);
      mac.update(idempotencyKey.getBytes(StandardCharsets.US_ASCII));
      mac.update((byte) 0);
      for (int i = 0; i < request.getCardNumber().length(); i++) {
        mac.update((byte) request.getCardNumber().charAt(i));
      }
      String metadata = "|" + request.getExpiryMonth() + "|" + request.getExpiryYear()
          + "|" + request.getCurrency() + "|" + request.getAmount();
      return Base64.getEncoder().encodeToString(
          mac.doFinal(metadata.getBytes(StandardCharsets.US_ASCII)));
    } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
      throw new IllegalStateException("Could not fingerprint payment request", ex);
    }
  }
}
