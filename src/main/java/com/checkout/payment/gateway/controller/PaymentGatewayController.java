package com.checkout.payment.gateway.controller;

import com.checkout.payment.gateway.exception.CommonExceptionHandler.RejectedPayment;
import com.checkout.payment.gateway.exception.InvalidPaymentIdException;
import com.checkout.payment.gateway.model.ErrorResponse;
import com.checkout.payment.gateway.model.PaymentRequestDto;
import com.checkout.payment.gateway.model.PaymentResponseDto;
import com.checkout.payment.gateway.service.PaymentGatewayService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.headers.Header;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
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
@Tag(name = "Payments", description = "Submit card payments and look up their status")
public class PaymentGatewayController {

  private static final Pattern UUID_V4 = Pattern.compile(
      "[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}",
      Pattern.CASE_INSENSITIVE);

  private final PaymentGatewayService paymentGatewayService;

  public PaymentGatewayController(PaymentGatewayService paymentGatewayService) {
    this.paymentGatewayService = paymentGatewayService;
  }

  @PostMapping
  @Operation(summary = "Submit a card payment", description = """
      Validate the request, store a pending payment, and ask the acquiring bank for authorization.
      If the bank outcome is unknown, retrieve the payment using its ID or Location header.
      """)
  @ApiResponses({
      @ApiResponse(responseCode = "201", description = "Payment authorized or declined",
          headers = @Header(name = "Location", description = "Path to retrieve the payment"),
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResponseDto.class))),
      @ApiResponse(responseCode = "400", description = "Invalid payment request",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = RejectedPayment.class))),
      @ApiResponse(responseCode = "502", description = "Unexpected bank response",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResponseDto.class))),
      @ApiResponse(responseCode = "503", description = "Acquiring bank unavailable",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResponseDto.class))),
      @ApiResponse(responseCode = "504", description = "Acquiring bank timed out",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResponseDto.class)))
  })
  public ResponseEntity<PaymentResponseDto> postPayment(@RequestBody PaymentRequestDto request) {
    PaymentResponseDto payment = paymentGatewayService.processPayment(request);
    return ResponseEntity.created(URI.create("/payment/" + payment.getId())).body(payment);
  }

  @GetMapping("/{id}")
  @Operation(summary = "Retrieve a payment", description = """
      Return the current payment status and card tail for a payment UUID v4.
      """)
  @ApiResponses({
      @ApiResponse(responseCode = "200", description = "Payment found",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = PaymentResponseDto.class))),
      @ApiResponse(responseCode = "400", description = "Invalid payment UUID v4",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class))),
      @ApiResponse(responseCode = "404", description = "Payment ID not found",
          content = @Content(mediaType = "application/json", schema = @Schema(implementation = ErrorResponse.class)))
  })
  public PaymentResponseDto getPayment(
      @Parameter(description = "Payment UUID v4", schema = @Schema(type = "string", format = "uuid"))
      @PathVariable String id) {
    if (!UUID_V4.matcher(id).matches()) {
      throw new InvalidPaymentIdException();
    }
    return paymentGatewayService.getPayment(UUID.fromString(id));
  }
}
