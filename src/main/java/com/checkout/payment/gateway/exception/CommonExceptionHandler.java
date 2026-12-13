package com.checkout.payment.gateway.exception;

import com.checkout.payment.gateway.enums.PaymentStatus;
import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import java.net.URI;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class CommonExceptionHandler {

  @ExceptionHandler(PaymentNotFoundException.class)
  public ResponseEntity<ErrorResponse> paymentNotFound(PaymentNotFoundException ex) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse(ex.getMessage()));
  }

  @ExceptionHandler(InvalidPaymentException.class)
  public ResponseEntity<RejectedPayment> invalidPayment(InvalidPaymentException ex) {
    return rejected(ex.getMessage());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<RejectedPayment> malformedPayment() {
    return rejected("Invalid payment JSON or field type");
  }

  @ExceptionHandler(InvalidPaymentIdException.class)
  public ResponseEntity<ErrorResponse> invalidPaymentId(InvalidPaymentIdException ex) {
    return ResponseEntity.badRequest().body(new ErrorResponse(ex.getMessage()));
  }

  @ExceptionHandler(PaymentAuthorizationException.class)
  public ResponseEntity<PaymentResponseDto> bankFailure(PaymentAuthorizationException ex) {
    PaymentResponseDto payment = ex.getPayment();
    return ResponseEntity.status(ex.getStatus())
        .location(URI.create("/payment/" + payment.getId()))
        .body(payment);
  }

  private ResponseEntity<RejectedPayment> rejected(String message) {
    return ResponseEntity.badRequest().body(new RejectedPayment(PaymentStatus.REJECTED, message));
  }

  public static final class RejectedPayment {

    private final PaymentStatus status;
    private final String message;

    private RejectedPayment(PaymentStatus status, String message) {
      this.status = status;
      this.message = message;
    }

    public PaymentStatus getStatus() {
      return status;
    }

    public String getMessage() {
      return message;
    }
  }
}
