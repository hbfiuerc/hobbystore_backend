# Payment flow

## VNPay lifecycle

1. `POST /api/orders` creates the order, reserves stock, consumes the coupon,
   and starts a 30-minute reservation for VNPay orders.
2. `POST /api/payment/vnpay/create` creates or reuses a 15-minute
   `PaymentAttempt`. The amount always comes from the database.
3. VNPay redirects the browser to the configured frontend return URL. The
   frontend calls `GET /api/payment/vnpay-return` to verify the signature and
   display the gateway result. This endpoint does not mutate the order.
4. VNPay calls `GET /api/payment/vnpay-ipn` server-to-server. Only this IPN
   applies the payment to the order. Repeated IPNs are idempotent.
5. A failed attempt leaves the order reserved so the customer can retry. When
   the 30-minute reservation expires, the scheduled task cancels the unpaid
   order and releases stock and coupon usage.

Configure this IPN URL in the VNPay merchant portal:

```text
https://<public-backend-host>/api/payment/vnpay-ipn
```

VNPay cannot call `localhost`. For sandbox testing, expose the backend through
an HTTPS tunnel or deploy it to a staging host, then register that public IPN
URL in the sandbox merchant portal.

## Safety guarantees

- Product rows are locked while stock is reserved, preventing overselling.
- Coupon usage is locked and released when an unpaid order expires or is
  cancelled.
- Every gateway attempt has a unique reference and immutable amount.
- A callback is checked in this order: signature, merchant, attempt, amount,
  previous processing state, then business update.
- A successful callback arriving after cancellation is marked
  `REFUND_PENDING` and raises an admin notification instead of silently
  reopening the order.
- Administrators cannot manually confirm an unpaid VNPay order.

## Local verification

Run the backend test suite:

```powershell
mvn test
```

The tests cover signed IPN processing, duplicate callbacks, return URL
read-only behavior, failed retries, successful payment application, and
automatic stock release after expiration.
