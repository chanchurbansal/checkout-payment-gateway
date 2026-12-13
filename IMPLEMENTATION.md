# Java Payment Gateway

A Spring Boot API that validates card payments, sends them to the Checkout.com bank simulator, and lets merchants retrieve the resulting payment by ID. See the [Checkout.com assessment brief](https://github.com/cko-recruitment/#assessment).

## Run locally

Use JDK 17 and Docker with Compose. From the repository root, start the bank simulator and the gateway in separate terminals.

```sh
docker compose up -d
./gradlew bootRun
```

The gateway listens on port 8090. Open [Swagger UI](http://localhost:8090/swagger-ui/index.html) to explore the API. The bank defaults to `http://localhost:8080`. Set `BANK_BASE_URL` to use another bank simulator address.

## Submit and retrieve a payment

Use synthetic card details with the simulator. The example expiry year should be in the future when you run it.

```sh
curl -i http://localhost:8090/payment \
  -H 'Content-Type: application/json' \
  -d '{
    "card_number": "222240534320007",
    "expiry_month": 4,
    "expiry_year": 2099,
    "currency": "GBP",
    "amount": 1050,
    "cvv": "012"
  }'
```

The gateway returns `201 Created` with a `Location` header such as `/payment/3f4cb106-17fb-4a18-bbe0-333de48696b9`. Both POST and GET return the following fields.

```json
{
  "id": "3f4cb106-17fb-4a18-bbe0-333de48696b9",
  "status": "Authorized",
  "cardNumberLastFour": "0007",
  "expiryMonth": 4,
  "expiryYear": 2099,
  "currency": "GBP",
  "amount": 1050
}
```

Retrieve the payment with `curl -i http://localhost:8090/payment/<id>`, using the ID from the POST response.

| Request or bank outcome | HTTP response | Payment status |
| --- | --- | --- |
| POST with a card ending in an odd digit | `201 Created` | `Authorized` |
| POST with a card ending in 2, 4, 6, or 8 | `201 Created` | `Declined` |
| POST with invalid fields or malformed JSON | `400 Bad Request` | `Rejected` |
| Bank unavailable, including a card ending in 0 | `503 Service Unavailable` | None |
| Bank request times out | `504 Gateway Timeout` | None |
| Bank returns an unexpected status or body | `502 Bad Gateway` | None |
| GET with a known ID | `200 OK` | Stored payment status |
| GET with an unknown or malformed ID | `404 Not Found` or `400 Bad Request`, respectively | None |

## Validation and storage

- Card number and CVV are digit strings of 14–19 and 3–4 characters, respectively. The last four card digits are also a string so leading zeroes are preserved.
- Expiry month and year are integers. Cards are valid through the end of their expiry month in UTC.
- The API accepts uppercase `GBP`, `USD`, or `EUR`. Amounts are positive integers in minor units within the Java `long` range. For example, 1050 represents GBP 10.50.
- The gateway calls the bank only after validation and stores authorized and declined payments in a thread-safe in-memory repository. Restarting the gateway clears that data.
- The bank client has a two-second connection timeout and a five-second read timeout. The gateway does not retry a failed authorization automatically because the bank may already have received it.

## Card data vault

1. The ingress validates the request, extracts the last four digits, then hands the full card number and CVV to the vault. It clears the request model’s references to both values and passes an opaque token and payment metadata to the service.
2. The vault keeps only AES-256-GCM ciphertext, a fresh 96-bit nonce, and the payment ID in a process-local map keyed by token. It generates the encryption key at startup and keeps it in memory.
3. The bank client consumes the token atomically before decryption. The token cannot be reused. The raw fields are reconstructed solely to send the authorization request, and the ingress discards any unused entry when the request ends. The vault never retains CVV after authorization, consistent with [PCI SSC guidance](https://www.pcisecuritystandards.org/faqs/1280/).

The `payment.card.audit` logger records vault storage, access requests, consumption, discards, and failures. Each event carries the gateway payment ID. Audit events exclude tokens, card numbers, CVVs, and ciphertext. The logs use the application’s normal sink.

The simulator uses local HTTP. Raw fields still exist transiently in process memory during HTTP decoding and bank request serialization. The in-memory key and standard application log sink are intended for this exercise. A production deployment would require TLS, managed keys, protected audit storage, and a PCI DSS assessment.

## Tests

```sh
./gradlew test
```

The tests run without Docker. They exercise the HTTP endpoints, verify the bank request, and check validation, retrieval, masking, and bank failures against a stubbed bank. Vault tests also verify ciphertext authentication, one-time consumption, cleanup, and audit output.
