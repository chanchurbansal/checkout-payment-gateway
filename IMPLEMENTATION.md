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
  -H 'Idempotency-Key: order-42-attempt-1' \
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
| Another request with the same key is in progress | `202 Accepted` | `Processing` |
| Key already used for a different payment | `409 Conflict` | None |
| Connection to the bank was refused before sending | `503 Service Unavailable` | `NotSent` |
| Bank unavailable, including a card ending in 0 | `503 Service Unavailable` | `OutcomeUnknown` |
| Bank request times out | `504 Gateway Timeout` | `OutcomeUnknown` |
| Bank returns an unexpected status or body | `502 Bad Gateway` | `OutcomeUnknown` |
| GET with a known ID | `200 OK` | Stored payment status |
| GET with an unknown or malformed ID | `404 Not Found` or `400 Bad Request`, respectively | None |

## Idempotency and retries

Send an optional `Idempotency-Key` header containing 1 to 128 visible ASCII characters. Use a unique key for each intended payment and reuse it when retrying that payment. A POST without a key starts a new payment.

The gateway validates the request and reserves a payment ID with status `Processing` before calling the bank. Reserving the key and payment ID is atomic, so concurrent submissions with the same key share one payment and at most one in-flight bank call. POST responses for reserved payments include a `Location` header. You can use it to look up the latest status. Replaying an authorized or declined payment returns its original ID, outcome, and `201 Created`.

The gateway uses a keyed fingerprint for the card number, expiry, currency, and amount to detect reuse of a key for different payment details. The CVV is excluded from the fingerprint and from storage.

A connection refusal allows the client to resend the request with the same key and payment ID. A timeout or an unexpected bank response leaves the outcome unknown. Reusing the key returns the known gateway outcome without another bank call. The simulator has no upstream idempotency or reconciliation API. Idempotency applies within one running gateway instance. A restart clears the stored payments and keys.

## Validation and storage

- Card number and CVV are digit strings of 14–19 and 3–4 characters, respectively. The last four card digits are also a string so leading zeroes are preserved.
- Expiry month and year are integers. Cards are valid through the end of their expiry month in UTC.
- The API accepts uppercase `GBP`, `USD`, or `EUR`. Amounts are positive integers in minor units within the Java `long` range. For example, 1050 represents GBP 10.50.
- The gateway calls the bank only after validation and stores masked payment details and the latest payment status in a thread-safe in-memory repository. Full card numbers and CVVs pass through the request and bank client and are excluded from stored payment records, responses, and application logs.
- The bank client has a two-second connection timeout and a five-second read timeout. The gateway does not retry a failed authorization automatically because the bank may already have received it.

## Tests

```sh
./gradlew test
```

The tests run without Docker. They exercise the HTTP endpoints, verify the bank request, and check validation, retrieval, masking, and bank failures against a stubbed bank. They also verify overlapping submissions, timeout replay, and retry after a refused connection.
