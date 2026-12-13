package com.checkout.payment.gateway.bank;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.function.BiPredicate;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class CardDataVault {

  private static final Logger AUDIT = LoggerFactory.getLogger("payment.card.audit");
  private static final int NONCE_BYTES = 12;
  private static final int TAG_BITS = 128;

  private final SecureRandom random = new SecureRandom();
  private final SecretKey key = generateKey();
  private final ConcurrentMap<UUID, EncryptedCard> cards = new ConcurrentHashMap<>();

  public UUID tokenize(UUID paymentId, String cardNumber, String cvv) {
    byte[] plaintext = new byte[1 + cardNumber.length() + cvv.length()];
    plaintext[0] = (byte) cardNumber.length();
    for (int i = 0; i < cardNumber.length(); i++) {
      plaintext[1 + i] = (byte) cardNumber.charAt(i);
    }
    for (int i = 0; i < cvv.length(); i++) {
      plaintext[1 + cardNumber.length() + i] = (byte) cvv.charAt(i);
    }

    UUID token = UUID.randomUUID();
    byte[] nonce = new byte[NONCE_BYTES];
    random.nextBytes(nonce);
    try {
      byte[] ciphertext = cipher(Cipher.ENCRYPT_MODE, nonce, token).doFinal(plaintext);
      cards.put(token, new EncryptedCard(paymentId, nonce, ciphertext));
      AUDIT.info("event=card_data_stored paymentId={}", paymentId);
      return token;
    } catch (GeneralSecurityException ex) {
      AUDIT.error("event=card_data_store_failed paymentId={}", paymentId);
      throw new IllegalStateException("Could not protect card data", ex);
    } finally {
      Arrays.fill(plaintext, (byte) 0);
    }
  }

  boolean consumeForAuthorization(UUID token, UUID paymentId, BiPredicate<String, String> authorize) {
    AUDIT.info("event=card_data_access_requested paymentId={} purpose=bank_authorization", paymentId);
    EncryptedCard card = cards.get(token);
    if (card == null || !card.paymentId.equals(paymentId) || !cards.remove(token, card)) {
      AUDIT.warn("event=card_data_access_denied paymentId={}", paymentId);
      throw new IllegalStateException("Card data is unavailable for authorization");
    }

    byte[] plaintext;
    try {
      plaintext = cipher(Cipher.DECRYPT_MODE, card.nonce, token).doFinal(card.ciphertext);
    } catch (GeneralSecurityException ex) {
      AUDIT.error("event=card_data_access_failed paymentId={}", paymentId);
      throw new IllegalStateException("Could not read protected card data", ex);
    }

    String cardNumber;
    String cvv;
    try {
      int cardNumberLength = plaintext[0];
      cardNumber = new String(plaintext, 1, cardNumberLength, StandardCharsets.US_ASCII);
      int cvvStart = 1 + cardNumberLength;
      cvv = new String(plaintext, cvvStart, plaintext.length - cvvStart, StandardCharsets.US_ASCII);
    } finally {
      Arrays.fill(plaintext, (byte) 0);
    }
    AUDIT.info("event=card_data_consumed paymentId={}", paymentId);
    return authorize.test(cardNumber, cvv);
  }

  public void discard(UUID token) {
    EncryptedCard discarded = cards.remove(token);
    if (discarded != null) {
      AUDIT.info("event=card_data_discarded paymentId={}", discarded.paymentId);
    }
  }

  private Cipher cipher(int mode, byte[] nonce, UUID token) throws GeneralSecurityException {
    Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
    cipher.init(mode, key, new GCMParameterSpec(TAG_BITS, nonce));
    cipher.updateAAD(token.toString().getBytes(StandardCharsets.US_ASCII));
    return cipher;
  }

  private static SecretKey generateKey() {
    try {
      KeyGenerator generator = KeyGenerator.getInstance("AES");
      generator.init(256);
      return generator.generateKey();
    } catch (GeneralSecurityException ex) {
      throw new IllegalStateException("Could not initialize the card data vault", ex);
    }
  }

  private static final class EncryptedCard {

    private final UUID paymentId;
    private final byte[] nonce;
    private final byte[] ciphertext;

    private EncryptedCard(UUID paymentId, byte[] nonce, byte[] ciphertext) {
      this.paymentId = paymentId;
      this.nonce = nonce;
      this.ciphertext = ciphertext;
    }
  }
}
