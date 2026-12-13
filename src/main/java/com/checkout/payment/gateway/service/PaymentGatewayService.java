package com.checkout.payment.gateway.service;

import com.checkout.payment.gateway.bank.BankClient;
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
import org.springframework.stereotype.Service;

@Service
public class PaymentGatewayService {

  private static final Set<String> CURRENCIES = Set.of("GBP", "USD", "EUR");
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
    return paymentsRepository.get(id).orElseThrow(() -> new EventProcessingException("Invalid ID"));
  }

  public PostPaymentResponse processPayment(PostPaymentRequest request) {
    validate(request);
    PaymentStatus status = bankClient.authorize(request)
        ? PaymentStatus.AUTHORIZED : PaymentStatus.DECLINED;
    String cardNumber = request.cardNumber();
    PostPaymentResponse payment = new PostPaymentResponse(UUID.randomUUID(), status,
        cardNumber.substring(cardNumber.length() - 4),
        request.expiryMonth(), request.expiryYear(), request.currency(), request.amount());
    paymentsRepository.add(payment);
    return payment;
  }

  private void validate(PostPaymentRequest request) {
    if (request.cardNumber() == null || !CARD_NUMBER.matcher(request.cardNumber()).matches()) {
      throw new InvalidPaymentException("card_number must contain 14 to 19 digits");
    }

    Integer month = request.expiryMonth();
    Integer year = request.expiryYear();
    if (month == null || month < 1 || month > 12) {
      throw new InvalidPaymentException("expiry_month must be between 1 and 12");
    }
    if (year == null || year < 1 || year > 9999) {
      throw new InvalidPaymentException("expiry_year must be a year between 1 and 9999");
    }
    if (YearMonth.of(year, month).isBefore(YearMonth.now(clock))) {
      throw new InvalidPaymentException("Card expiry has passed");
    }
    if (request.currency() == null || !CURRENCIES.contains(request.currency())) {
      throw new InvalidPaymentException("currency must be GBP, USD, or EUR");
    }
    if (request.amount() == null || request.amount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
    if (request.cvv() == null || !CVV.matcher(request.cvv()).matches()) {
      throw new InvalidPaymentException("cvv must contain 3 or 4 digits");
    }
  }
}
