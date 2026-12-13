package com.checkout.payment.gateway.ingress;

import com.checkout.payment.gateway.bank.CardDataVault;
import com.checkout.payment.gateway.enums.PaymentCurrency;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.model.TokenizedPaymentRequest;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import java.time.Clock;
import java.time.YearMonth;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class PaymentIngress {

  private static final Set<PaymentCurrency> SUPPORTED_CURRENCIES =
      Set.of(PaymentCurrency.GBP, PaymentCurrency.USD, PaymentCurrency.EUR);
  private static final Pattern CARD_NUMBER = Pattern.compile("[0-9]{14,19}");
  private static final Pattern CVV = Pattern.compile("[0-9]{3,4}");

  private final CardDataVault cardDataVault;
  private final PaymentGatewayService paymentGatewayService;
  private final Clock clock;

  public PaymentIngress(CardDataVault cardDataVault, PaymentGatewayService paymentGatewayService,
      Clock clock) {
    this.cardDataVault = cardDataVault;
    this.paymentGatewayService = paymentGatewayService;
    this.clock = clock;
  }

  public PostPaymentResponse process(PostPaymentRequest request) {
    TokenizedPaymentRequest payment = tokenize(request);
    try {
      return paymentGatewayService.processPayment(payment);
    } finally {
      cardDataVault.discard(payment.getCardToken());
    }
  }

  private TokenizedPaymentRequest tokenize(PostPaymentRequest request) {
    try {
      PaymentCurrency currency = validate(request);
      String cardNumber = request.getCardNumber();
      String lastFour = cardNumber.substring(cardNumber.length() - 4);
      UUID paymentId = UUID.randomUUID();
      UUID token = cardDataVault.tokenize(paymentId, cardNumber, request.getCvv());
      return new TokenizedPaymentRequest(paymentId, token, lastFour,
          request.getExpiryMonth(), request.getExpiryYear(), currency, request.getAmount());
    } finally {
      request.clearCardData();
    }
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
