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
| Bank unavailable, including a card ending in 0 | `503 Service Unavailable` | `OutcomeUnknown` |
| Bank request times out | `504 Gateway Timeout` | `OutcomeUnknown` |
| Bank returns an unexpected status or body | `502 Bad Gateway` | `OutcomeUnknown` |
| GET with a known ID | `200 OK` | Stored payment status |
| GET with an unknown or malformed ID | `404 Not Found` or `400 Bad Request`, respectively | None |

## Validation and storage

- Card number and CVV are digit strings of 14–19 and 3–4 characters, respectively. The last four card digits are also a string so leading zeroes are preserved.
- Expiry month and year are integers. Cards are valid through the end of their expiry month in UTC.
- The API accepts uppercase `GBP`, `USD`, or `EUR`. Amounts are positive integers in minor units within the Java `long` range. For example, 1050 represents GBP 10.50.
- After validation, the gateway stores a payment ID, masked card details, and status `Pending` in memory before calling the bank. Each valid POST starts a new payment. The gateway updates the stored status when the bank responds. Bank failures return the payment ID and `Location` so the caller can retrieve the `OutcomeUnknown` payment. Full card numbers and CVVs pass through the request and bank client and are excluded from stored payment records, responses, and application logs.
- The bank client has a two-second connection timeout and a five-second read timeout. The gateway does not retry a failed authorization automatically because the bank may already have received it.

## Tests

```sh
./gradlew test
```

The tests run without Docker. They exercise the HTTP endpoints, verify the bank request, and check validation, retrieval, masking, and bank failures against a stubbed bank. They also verify the pending state before the bank responds, and that a timeout leaves a retrievable payment.
