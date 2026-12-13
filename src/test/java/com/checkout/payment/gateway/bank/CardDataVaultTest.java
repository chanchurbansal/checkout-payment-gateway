package com.checkout.payment.gateway.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.util.ReflectionTestUtils;

@ExtendWith(OutputCaptureExtension.class)
class CardDataVaultTest {

  private static final String CARD_NUMBER = "222240534320007";
  private static final String CVV = "012";

  private final CardDataVault vault = new CardDataVault();
  private final UUID paymentId = UUID.randomUUID();

  @Test
  void storesAuthenticatedCiphertextWithAFreshNonceForEachToken() {
    UUID firstToken = vault.tokenize(paymentId, CARD_NUMBER, CVV);
    UUID secondToken = vault.tokenize(paymentId, CARD_NUMBER, CVV);
    Object firstEntry = entries().get(firstToken);
    Object secondEntry = entries().get(secondToken);

    byte[] firstNonce = (byte[]) ReflectionTestUtils.getField(firstEntry, "nonce");
    byte[] secondNonce = (byte[]) ReflectionTestUtils.getField(secondEntry, "nonce");
    byte[] ciphertext = (byte[]) ReflectionTestUtils.getField(firstEntry, "ciphertext");

    assertThat(firstToken).isNotEqualTo(secondToken);
    assertThat(firstNonce).hasSize(12).isNotEqualTo(secondNonce);
    assertThat(ciphertext).hasSize(1 + CARD_NUMBER.length() + CVV.length() + 16);
    assertThat(new String(ciphertext, StandardCharsets.ISO_8859_1)).doesNotContain(CARD_NUMBER);
    ciphertext[0] ^= 1;
    assertThatThrownBy(() -> vault.consumeForAuthorization(firstToken, paymentId, (pan, cvv) -> {
      throw new AssertionError("Tampered card data reached the bank");
    })).isInstanceOf(IllegalStateException.class).hasMessage("Could not read protected card data");
    assertThat(entries()).doesNotContainKey(firstToken);
  }

  @Test
  void consumesTokenBeforeCallingBankAndAuditsWithoutSecrets(CapturedOutput output) {
    UUID token = vault.tokenize(paymentId, CARD_NUMBER, CVV);
    assertThat(vault.consumeForAuthorization(token, paymentId, (pan, cvv) -> {
      assertThat(entries()).isEmpty();
      assertThat(pan).isEqualTo(CARD_NUMBER);
      assertThat(cvv).isEqualTo(CVV);
      return true;
    })).isTrue();

    assertThatThrownBy(() -> vault.consumeForAuthorization(token, paymentId, (pan, cvv) -> true))
        .isInstanceOf(IllegalStateException.class);

    assertThat(output.getAll()).contains(
        "event=card_data_stored paymentId=" + paymentId,
        "event=card_data_access_requested paymentId=" + paymentId + " purpose=bank_authorization",
        "event=card_data_consumed paymentId=" + paymentId,
        "event=card_data_access_denied paymentId=" + paymentId)
        .doesNotContain(CARD_NUMBER, token.toString(), "cvv=", "cardNumber=");
  }

  @Test
  void wrongPaymentCannotConsumeTokenAndDiscardRemovesUnusedEntry() {
    UUID token = vault.tokenize(paymentId, CARD_NUMBER, CVV);
    assertThatThrownBy(() -> vault.consumeForAuthorization(
        token, UUID.randomUUID(), (pan, cvv) -> true)).isInstanceOf(IllegalStateException.class);
    assertThat(entries()).containsKey(token);

    vault.discard(token);
    assertThat(entries()).isEmpty();
    assertThatThrownBy(() -> vault.consumeForAuthorization(token, paymentId, (pan, cvv) -> true))
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void failedBankCallDoesNotLeaveCardDataInVault() {
    UUID token = vault.tokenize(paymentId, CARD_NUMBER, CVV);
    assertThatThrownBy(() -> vault.consumeForAuthorization(token, paymentId, (pan, cvv) -> {
      throw new IllegalStateException("Bank unavailable");
    })).hasMessage("Bank unavailable");
    assertThat(entries()).isEmpty();
  }

  @SuppressWarnings("unchecked")
  private Map<UUID, ?> entries() {
    return (Map<UUID, ?>) ReflectionTestUtils.getField(vault, "cards");
  }
}
