package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.model.Payment;
import com.checkout.payment.gateway.model.PaymentRequest;
import com.checkout.payment.gateway.model.PaymentResponse;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payment")
public class PaymentGatewayController {

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @PostMapping
  public ResponseEntity<PaymentResponse> postPayment(@RequestBody PaymentRequest request,
      @RequestHeader(value = "Idempotency-Key", required = false) String key) {
    Payment payment = paymentGatewayService.processPayment(request, key);
    HttpStatus status = switch (payment.getStatus()) {
      case AUTHORIZED, DECLINED -> HttpStatus.CREATED;
      case PROCESSING -> HttpStatus.ACCEPTED;
      case NOT_SENT, OUTCOME_UNKNOWN -> payment.getBankFailureStatus();
      case REJECTED -> throw new IllegalStateException("Rejected requests have no payment record");
    };
    return ResponseEntity.status(status)
        .location(URI.create("/payment/" + payment.getId()))
        .body(payment.toResponse());
  }

  @GetMapping("/{id}")
  public PaymentResponse getPaymentById(@PathVariable UUID id) {
    return paymentGatewayService.getPaymentById(id);
  }
}
