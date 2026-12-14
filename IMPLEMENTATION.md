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

Retrieve the payment with `curl -i http://localhost:8090/payment/<id>`, using the ID from the POST response. Payment IDs use the standard hyphenated UUID v4 format. Uppercase and lowercase hexadecimal digits are accepted.

| Request or bank outcome | HTTP response | Payment status |
| --- | --- | --- |
| POST with a card ending in an odd digit | `201 Created` | `Authorized` |
| POST with a card ending in 2, 4, 6, or 8 | `201 Created` | `Declined` |
| POST with invalid fields or malformed JSON | `400 Bad Request` | `Rejected` |
| Bank unavailable, including a card ending in 0 | `503 Service Unavailable` | `OutcomeUnknown` |
| Bank request times out | `504 Gateway Timeout` | `OutcomeUnknown` |
| Bank returns an unexpected status or body | `502 Bad Gateway` | `OutcomeUnknown` |
| GET with a known UUID v4 | `200 OK` | `Authorized`, `Declined`, `Pending`, or `OutcomeUnknown` |
| GET with an unknown UUID v4 | `404 Not Found` | None |
| GET with an ID outside the UUID v4 format | `400 Bad Request` | None |

### Additional GET statuses

The assignment lists `Authorized` and `Declined` for payment retrieval. This implementation also exposes two statuses because it saves the payment before calling the bank. [Assignment retrieval requirements](https://github.com/cko-recruitment/#retrieving-a-payments-details)

- `Pending` means the bank call has yet to complete. A lookup can show this status while authorization is in progress.
- `OutcomeUnknown` means the bank call ended without a confirmed decision, for example after a timeout. The payment stays retrievable so the merchant can distinguish an unresolved attempt from a bank decline.

## Validation and storage

- Card number and CVV are digit strings of 14–19 and 3–4 characters, respectively. The last four card digits are also a string so leading zeroes are preserved.
- Expiry month and year are integers. The expiry month may be the current month because a card remains valid through the end of that month in UTC.
- The API accepts the ISO 4217 codes in `payments.supported-currencies`. The default is `GBP,USD,EUR`. Change the comma-separated list in `src/main/resources/application.properties` or override the Spring property to change supported currencies without editing Java code. Currency matching is case-insensitive for both the configuration and requests. The gateway sends and stores uppercase codes. Amounts are positive integers in minor units within the Java `long` range. For example, 1050 represents GBP 10.50.
- After validation, the gateway stores a payment ID, masked card details, and status `Pending` in memory before calling the bank. Each valid POST starts a new payment. The gateway updates the stored status when the bank responds. Bank failures return the payment ID and `Location` so the caller can retrieve the `OutcomeUnknown` payment. Full card numbers and CVVs pass through the request and bank client and are excluded from stored payment records, responses, and application logs.
- The bank client has a two-second connection timeout and a five-second read timeout. The gateway does not retry a failed authorization automatically because the bank may already have received it.

## Tests

```sh
./gradlew test
```

The tests run without Docker. They exercise the HTTP endpoints, verify the bank request, and check validation, retrieval, masking, and bank failures against a stubbed bank. They also verify the pending state before the bank responds, and that a timeout leaves a retrievable payment.

## Out of scope

| Production concern | What a production implementation would cover |
| --- | --- |
| Persistent payment storage | Store payment IDs, masked card details, status, and timestamps in a durable database. Preserve records across restarts and support lookups across gateway instances. |
| Secure storage of payment-critical data | Use a payment provider token or a dedicated card vault if full card numbers need to be retained. Protect any retained card numbers with encryption and restricted access. Discard CVV after authorization, even if encrypted. [PCI SSC guidance on CVV retention](https://www.pcisecuritystandards.org/faqs/1280/) |
| Payment retries and reconciliation | Reconcile an `OutcomeUnknown` payment with the bank before retrying. Retry when the bank confirms the original request was never processed or supports idempotent replay. |
| Idempotency keys | Atomically associate a merchant-scoped key with a payment ID in durable storage so repeated or concurrent submissions share one authorization attempt. |
| Bank credentials and encryption keys | Use TLS for the bank connection, manage and rotate bank credentials in a secrets manager, and manage encryption keys separately through a key management service. |
| Rate limiting | Apply per-merchant request limits and return `429 Too Many Requests` when a caller exceeds its limit. |
| Audit logging and PCI DSS | Record access to cardholder data and security-relevant actions without logging card numbers or CVVs. Protect audit logs from tampering, control access, and define retention and review procedures. The simulator exercise does not assess PCI DSS compliance. [PCI DSS overview](https://www.pcisecuritystandards.org/standards/pci-dss/) |

## Logs and metrics

The gateway writes JSON to stdout. Match the response header `X-Request-ID` to
`request_id` in the logs. Authorization events include `payment_id` and
`payment_status`. Decisions log at INFO, rejected submissions at WARN, and
bank failures at ERROR with the gateway HTTP status. The `stack_trace` field
includes exception types and stack frames for each cause. Bank failure traces
omit exception messages because they may contain raw response data.

Spring Boot Actuator exposes metrics on loopback at
`http://127.0.0.1:8091/actuator/metrics`. Append a metric name to inspect it.
All four custom metrics and their tag values start at zero on each restart.
Spring registers HTTP request metrics as requests arrive.

| Metric | Measurement |
| --- | --- |
| `payments.processed` | Count by status (Authorized, Declined, OutcomeUnknown) |
| `payments.rejected` | Count by reason (validation or malformed) |
| `bank.authorization.duration` | Bank call count and duration, including failures |
| `bank.authorization.errors` | Count by gateway HTTP status (502, 503, 504) |
| `http.server.requests` | HTTP request count and duration by route, method and status |
