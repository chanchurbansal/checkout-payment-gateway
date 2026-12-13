package com.checkout.payment.gateway.validator;

import com.checkout.payment.gateway.configuration.PaymentsConfiguration;
import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.Currency;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(3)
class TransactionAmountValidator implements AbstractValidator {

  private static final Pattern CURRENCY_CODE = Pattern.compile("[A-Za-z]{3}");

  private final Set<String> supportedCurrencies;

  TransactionAmountValidator(PaymentsConfiguration paymentsConfiguration) {
    supportedCurrencies = paymentsConfiguration.getSupportedCurrencies().stream()
        .map(TransactionAmountValidator::configuredCurrencyCode)
        .collect(Collectors.toUnmodifiableSet());
    if (supportedCurrencies.isEmpty()) {
      throw new IllegalArgumentException("At least one payment currency must be configured");
    }
  }

  @Override
  public void validate(PaymentRequestDto request) {
    String currency = request.getCurrency();
    if (currency == null || !CURRENCY_CODE.matcher(currency).matches()
        || !supportedCurrencies.contains(currency.toUpperCase(Locale.ROOT))) {
      throw new InvalidPaymentException("currency must be a supported currency code");
    }
    if (request.getAmount() == null || request.getAmount() <= 0) {
      throw new InvalidPaymentException("amount must be a positive integer in minor units");
    }
  }

  private static String configuredCurrencyCode(String currency) {
    if (!CURRENCY_CODE.matcher(currency).matches()) {
      throw new IllegalArgumentException("Configured payment currency must be a three-letter ISO code");
    }
    return Currency.getInstance(currency.toUpperCase(Locale.ROOT)).getCurrencyCode();
  }
}
