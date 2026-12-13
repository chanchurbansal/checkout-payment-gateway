package com.checkout.payment.gateway.model;

import static org.assertj.core.api.Assertions.assertThat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentRequestDtoTest {

  @Test
  void keepsCardDataWriteOnlyAndPreservesLeadingZeroesInTheTail() throws Exception {
    ObjectMapper mapper = new ObjectMapper();
    PaymentRequestDto request = mapper.readValue("""
        {"card_number":"222240534320007","expiry_month":4,"expiry_year":2030,
         "currency":"CAD","amount":1050,"cvv":"012"}
        """, PaymentRequestDto.class);

    assertThat(request.getCvv()).isEqualTo("012");
    assertThat(request.getCardTail()).isEqualTo("0007");
    assertThat(request.toString()).doesNotContain("222240534320007", "012");
    JsonNode serialized = mapper.valueToTree(request);
    assertThat(serialized.has("card_number")).isFalse();
    assertThat(serialized.has("cardNumber")).isFalse();
    assertThat(serialized.has("cvv")).isFalse();
    assertThat(serialized.has("cardTail")).isFalse();
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", "123"})
  void hasNoTailForMissingOrShortNumbers(String cardNumber) {
    PaymentRequestDto request = new PaymentRequestDto(cardNumber, 4, 2030, "CAD", 1050L, "012");
    assertThat(request.getCardTail()).isNull();
  }
}
