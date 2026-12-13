package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.exception.EventProcessingException;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PostPaymentRequest;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.repository.PaymentsRepository;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Logger LOG = LoggerFactory.getLogger(PaymentGatewayService.class);

  private static final Set<PaymentCurrency> SUPPORTED_CURRENCIES =
      Set.of(PaymentCurrency.GBP, PaymentCurrency.USD, PaymentCurrency.EUR);
  private static final Pattern CARD_NUMBER = Pattern.compile("[0-9]{14,19}");
  private static final Pattern CVV = Pattern.compile("[0-9]{3,4}");

  private final PaymentsRepository paymentsRepository;
  private final BankClient bankClient;
  private final Clock clock;

  public PaymentGatewayService(PaymentsRepository paymentsRepository, BankClient bankClient,
      Clock clock) {
    this.paymentsRepository = paymentsRepository;
    this.bankClient = bankClient;
    this.clock = clock;
  }

  public PostPaymentResponse getPaymentById(UUID id) {
    LOG.debug("Looking up payment {}", id);
    return paymentsRepository.get(id).orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public PostPaymentResponse processPayment(PostPaymentRequest request) {
    PaymentCurrency currency = validate(request);
    UUID paymentId = UUID.randomUUID();
    LOG.debug("Requesting bank authorization for payment {}", paymentId);
    PaymentStatus status = bankClient.authorize(request)
        ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
    String cardNumber = request.getCardNumber();
    PostPaymentResponse payment = new PostPaymentResponse(paymentId, status,
        cardNumber.substring(cardNumber.length() - 4), request.getExpiryMonth(),
        request.getExpiryYear(), currency, request.getAmount());
    paymentsRepository.add(payment);
    LOG.debug("Stored payment {} with status {}", paymentId, status);
    return payment;
  }

  private PaymentCurrency validate(PostPaymentRequest request) {
    if (request.getCardNumber() == null || !CARD_NUMBER.matcher(request.getCardNumber()).matches()) {
      throw new InvalidPaymentException("card_number must contain 14 to 19 digits");
    }

    Integer month = request.getExpiryMonth();
    Integer year = request.getExpiryYear();
    if (month == null || month < 1 || month > 12) {
      throw new InvalidPaymentException("expiry_month must be between 1 and 12");
    }
    if (year == null || year < 1 || year > 9999) {
      throw new InvalidPaymentException("expiry_year must be a year between 1 and 9999");
    }
    if (YearMonth.of(year, month).isBefore(YearMonth.now(clock))) {
      throw new InvalidPaymentException("Card expiry has passed");
    }
    PaymentCurrency currency = SUPPORTED_CURRENCIES.stream()
        .filter(value -> value.name().equals(request.getCurrency()))
        .findFirst()
        .orElseThrow(() -> new InvalidPaymentException("currency must be GBP, USD, or EUR"));
    if (request.getAmount() == null || request.getAmount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
    if (request.getCvv() == null || !CVV.matcher(request.getCvv()).matches()) {
      throw new InvalidPaymentException("cvv must contain 3 or 4 digits");
    }
    return currency;
  }
}
