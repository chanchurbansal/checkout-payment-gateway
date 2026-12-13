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
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

@RestControllerAdvice
public class CommonExceptionHandler {

  @ExceptionHandler(EventProcessingException.class)
  public ResponseEntity<ErrorResponse> paymentNotFound() {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorResponse("PaymentID not found"));
  }

  @ExceptionHandler(InvalidPaymentException.class)
  public ResponseEntity<RejectedPayment> invalidPayment(InvalidPaymentException ex) {
    return rejected(ex.getMessage());
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  public ResponseEntity<RejectedPayment> malformedPayment() {
    return rejected("Invalid payment JSON or field type");
  }

  @ExceptionHandler(MethodArgumentTypeMismatchException.class)
  public ResponseEntity<ErrorResponse> invalidPaymentId() {
    return ResponseEntity.badRequest().body(new ErrorResponse("Invalid payment ID"));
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
