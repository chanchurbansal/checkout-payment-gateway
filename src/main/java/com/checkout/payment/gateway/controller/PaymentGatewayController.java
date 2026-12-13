package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.exception.InvalidPaymentIdException;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Schema;
import java.net.URI;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payment")
public class PaymentGatewayController {

  private static final Pattern UUID_V4 = Pattern.compile(
      "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}",
      Pattern.CASE_INSENSITIVE);

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @PostMapping
  public ResponseEntity<PaymentResponseDto> postPayment(@RequestBody PaymentRequestDto request) {
    PaymentResponseDto payment = paymentGatewayService.processPayment(request);
    return ResponseEntity.created(URI.create("/payment/" + payment.getId())).body(payment);
  }

  @GetMapping("/{id}")
  public PaymentResponseDto getPayment(
      @Parameter(description = "Payment UUID v4", schema = @Schema(type = "string", format = "uuid"))
      @PathVariable String id) {
    if (!UUID_V4.matcher(id).matches()) {
      throw new InvalidPaymentIdException();
    }
    return paymentGatewayService.getPayment(UUID.fromString(id));
  }
}
