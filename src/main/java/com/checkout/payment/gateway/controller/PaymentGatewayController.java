package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.ingress.PaymentIngress;
import com.checkout.payment.gateway.ingress.PostPaymentRequest;
import com.checkout.payment.gateway.model.PostPaymentResponse;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import java.net.URI;
import java.util.UUID;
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

  private final PaymentIngress paymentIngress;
  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentIngress paymentIngress,
      PaymentGatewayService paymentGatewayService) {
    this.paymentIngress = paymentIngress;
    this.paymentGatewayService = paymentGatewayService;
  }

  @PostMapping
  public ResponseEntity<PostPaymentResponse> postPayment(@RequestBody PostPaymentRequest request) {
    PostPaymentResponse payment = paymentIngress.process(request);
    return ResponseEntity.created(URI.create("/payment/" + payment.getId())).body(payment);
  }

  @GetMapping("/{id}")
  public PostPaymentResponse getPaymentById(@PathVariable UUID id) {
    return paymentGatewayService.getPaymentById(id);
  }
}
