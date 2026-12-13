package com.checkout.payment.gateway.validator;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.checkout.payment.gateway.exception.InvalidPaymentException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class PaymentValidatorTest {

  private final AbstractValidator cardData = mock(AbstractValidator.class);
  private final AbstractValidator cardExpiry = mock(AbstractValidator.class);
  private final AbstractValidator transaction = mock(AbstractValidator.class);
  private final PaymentValidator validator =
      new PaymentValidator(List.of(cardData, cardExpiry, transaction));
  private final PaymentRequestDto request =
      new PaymentRequestDto("12345678901234", 4, 2030, "GBP", 100L, "012");

  @Test
  void runsEveryValidatorInOrder() {
    validator.validate(request);

    InOrder order = inOrder(cardData, cardExpiry, transaction);
    order.verify(cardData).validate(request);
    order.verify(cardExpiry).validate(request);
    order.verify(transaction).validate(request);
  }

  @Test
  void stopsAtFirstFailure() {
    InvalidPaymentException failure = new InvalidPaymentException("Invalid expiry");
    doThrow(failure).when(cardExpiry).validate(request);

    assertThatThrownBy(() -> validator.validate(request)).isSameAs(failure);
    verifyNoInteractions(transaction);
  }
}
