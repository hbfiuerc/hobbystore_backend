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

## Chạy thử VNPay Sandbox

1. Lấy `TMN Code` và `Hash Secret` từ [VNPay Sandbox](https://sandbox.vnpayment.vn/devreg).
   Nếu email đã đăng ký, tìm thư Sandbox cũ để lấy mã merchant và liên hệ
   [hỗ trợ kỹ thuật VNPay](https://sandbox.vnpayment.vn/apis/contact/) để đổi
   secret hoặc cập nhật IPN. Thay secret nếu bản cũ từng xuất hiện trong Git.
2. Dùng một địa chỉ HTTPS công khai cố định trỏ vào Spring Boot. Với môi trường
   staging, dùng hostname của backend đã triển khai. Với máy cá nhân, có thể
   dùng một tunnel có hostname cố định. Giữ backend và tunnel đang chạy khi test.
3. Đăng ký IPN với VNPay theo mẫu dưới đây. Thay hostname mẫu bằng hostname thật.

```text
https://<backend-https>/api/payment/vnpay-ipn
```

4. Điền các giá trị vào `.env` trong thư mục backend và khởi động lại. Khi
   trình duyệt thanh toán trên cùng máy đang chạy React, dùng Return URL dưới
   đây. Đổi sang URL frontend đã triển khai nếu thanh toán từ máy khác.

```properties
VNPAY_TMN_CODE=
VNPAY_HASH_SECRET=
VNPAY_RETURN_URL=http://localhost:5173/payment-result
```

5. Gọi thử IPN công khai từ mạng ngoài khi đã điền khóa. Một yêu cầu GET không
   kèm tham số sẽ nhận JSON có `RspCode=97`. Kết quả này chỉ xác nhận endpoint
   có thể truy cập. Sau đó đặt một đơn có số tiền cần trả từ 5.000 đồng và thanh
   toán bằng [thẻ test VNPay](https://sandbox.vnpayment.vn/apis/docs/gioi-thieu/).
6. Kiểm tra trang kết quả và chi tiết đơn. Đơn thanh toán toàn bộ phải thành
   `PAID` / `CONFIRMED`. Đơn đặt cọc còn dư nợ phải thành `PARTIALLY_PAID` /
   `DEPOSITED`. Thử hủy ở cổng để kiểm tra chức năng thanh toán lại từ chi tiết đơn.

Return URL phục vụ trình duyệt. IPN là callback từ máy chủ VNPay để ghi nhận
thanh toán. Nếu trang kết quả cứ chờ xác nhận, kiểm tra URL IPN đã đăng ký,
kết nối HTTPS và lịch sử gửi IPN của phía VNPay.

Checkout đọc `GET /api/payment/vnpay/availability` để biết backend đã có đủ
hai khóa. Khi thiếu khóa, COD vẫn dùng được với sản phẩm thường. Khi đã cấu
hình, số tiền phải trả VNPay lớn hơn 0 cần là số nguyên VND từ 5.000 đồng.
Đơn được giảm về 0 đồng ở bước hiện tại được xử lý nội bộ và mở chi tiết đơn.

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
