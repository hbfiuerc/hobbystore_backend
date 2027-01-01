# Triển khai bản test JP Hobby Store

Bản test chạy trên một VPS Linux với Docker Compose. Caddy phục vụ website React và chuyển các đường dẫn `/api` và `/ws` vào Spring Boot. MySQL và Qdrant có volume riêng, chỉ truy cập được qua mạng Docker. Người test chỉ cần một địa chỉ HTTPS.

## 1. Chuẩn bị máy chủ

- Cần một VPS có IP công khai, cài Docker Engine và Docker Compose v2. Tạo bản ghi DNS `A` cho tên miền hoặc tên miền phụ trỏ tới IP của VPS. Cho phép truy cập cổng 80 và 443 để Caddy phục vụ HTTPS. [Docker Compose trên máy chủ](https://docs.docker.com/compose/how-tos/production/) · [Caddy HTTPS](https://caddyserver.com/docs/quick-starts/https)
- Đặt hai repo cùng cấp trên máy chủ với tên `hobbystore` và `hobbystore-frontend`. Dùng phiên bản có các file cấu hình triển khai trong cả hai repo. Nếu thư mục frontend có tên khác, điền đường dẫn tương ứng vào `FRONTEND_DIR`.
- Dùng cơ sở dữ liệu và tài khoản dành riêng cho test. Chuẩn bị sản phẩm, địa chỉ giao hàng và đơn hàng mẫu. Nếu cần chuyển danh mục hiện có, chỉ đưa dữ liệu danh mục đã rà soát vào staging, giữ dữ liệu khách hàng thật ở môi trường nguồn.

## 2. Điền cấu hình

Từ thư mục `hobbystore` trên VPS, tạo file cấu hình riêng và giới hạn quyền đọc.

```bash
install -m 600 deploy/.env.example .env.staging
```

Điền `PUBLIC_ORIGIN` bằng URL thật, ví dụ `https://test.example.com`, không thêm dấu `/` ở cuối. Tạo hai mật khẩu MySQL khác nhau và một khóa JWT của riêng staging. Chạy lệnh tạo mật khẩu hai lần và lưu hai kết quả vào `MYSQL_PASSWORD` và `MYSQL_ROOT_PASSWORD`.

```bash
openssl rand -hex 24
openssl rand -base64 48
```

Dùng kết quả Base64 cho `JWT_SECRET`. Giữ `.env.staging` trên VPS, và sao lưu khóa cùng cấu hình ở nơi lưu trữ bí mật của bạn.

### Bật các tích hợp cần dùng

| Tính năng | Cấu hình cho bản test |
| --- | --- |
| COD | Dùng sản phẩm thường còn hàng. Có thể kiểm tra ngay sau khi tạo dữ liệu mẫu. |
| VNPay Sandbox | Điền `VNPAY_TMN_CODE` và `VNPAY_HASH_SECRET`. Đăng ký IPN `https://test.example.com/api/payment/vnpay-ipn` cho đúng merchant Sandbox. Compose đặt Return URL thành `https://test.example.com/payment-result`. Đơn đặt trước cần VNPay để thanh toán. |
| Chatbot RAG | Điền `GEMINI_API_KEY`, đặt `RAG_ENABLED=true`. Sau khi có sản phẩm, vào `/admin/rag` và bấm **Lập lại toàn bộ chỉ mục**. Qdrant staging khởi tạo với dữ liệu riêng. |
| Ảnh sản phẩm | Điền bộ `CLOUDINARY_*` để tải ảnh lên từ trang quản trị. Ảnh của dữ liệu mẫu phải có URL truy cập được từ trình duyệt của người test. |
| Email | Luồng đăng ký và quên mật khẩu cần OTP qua email. Dùng `MAIL_PROVIDER=smtp` với `MAIL_USERNAME` và `MAIL_PASSWORD` nếu nền tảng cho phép SMTP. Trên Railway Free hoặc Trial, dùng cấu hình Brevo bên dưới. |
| Đăng nhập Google | Điền `GOOGLE_CLIENT_ID` và khai báo `PUBLIC_ORIGIN` trong **Authorized JavaScript origins** của OAuth client. Nếu màn hình OAuth ở chế độ Testing, thêm các tài khoản Google cần test. Rebuild frontend sau khi thay client ID. |

[VNPay Sandbox](https://sandbox.vnpayment.vn/apis/docs/thanh-toan-pay/pay.html) · [Cấu hình Cloudinary](https://cloudinary.com/documentation/how_to_integrate_cloudinary) · [Gemini API keys](https://ai.google.dev/gemini-api/docs/api-key) · [Gmail App Passwords](https://support.google.com/accounts/answer/185833) · [Google Identity Services](https://developers.google.com/identity/gsi/web/guides/get-google-api-clientid)

## 3. Khởi động bản test

```bash
docker compose --env-file .env.staging -f compose.staging.yml config --quiet
docker compose --env-file .env.staging -f compose.staging.yml up -d --build
docker compose --env-file .env.staging -f compose.staging.yml ps
```

Khi frontend lên nhưng API chưa phản hồi, kiểm tra nhật ký `backend`, `db` và `web`. Spring Boot sẽ tạo bảng trên cơ sở dữ liệu staging trống. Dùng tài khoản admin riêng để thêm danh mục và sản phẩm mẫu. Tạo tài khoản đó bằng đăng ký với OTP hoặc đăng nhập Google đã cấu hình xong, rồi quản trị viên máy chủ có thể cấp quyền lần đầu trong database staging.

```bash
docker compose --env-file .env.staging -f compose.staging.yml exec db mysql -u hobbystore -p hobbystore
```

Thay địa chỉ mẫu bằng email của tài khoản staging đã tạo và chạy trong MySQL.

```sql
INSERT INTO user_roles (user_id, role_id)
SELECT u.id, r.id
FROM users u
JOIN roles r ON r.name = 'ROLE_ADMIN'
WHERE u.email = 'admin-staging@example.com'
  AND NOT EXISTS (
      SELECT 1 FROM user_roles ur WHERE ur.user_id = u.id AND ur.role_id = r.id
  );
```

Đăng xuất rồi đăng nhập lại để nhận token với quyền mới. Chỉ chia sẻ URL và tài khoản khách hàng với người test.

## 4. Kiểm tra trước khi gửi link

1. Mở website trên thiết bị hoặc mạng khác. Mở trực tiếp một trang con như `/products` rồi tải lại. Kiểm tra ảnh, đăng ký, đăng nhập và giỏ hàng.
2. Đặt một đơn COD và mở lại trong lịch sử. Đăng nhập tài khoản quản trị để kiểm tra đơn mới và thông báo.
3. Khi đã bật VNPay, gọi `https://test.example.com/api/payment/vnpay-ipn` từ mạng ngoài. Phản hồi JSON `RspCode=97` cho một yêu cầu trống xác nhận URL đã tới backend. Đặt một đơn Sandbox mới và kiểm tra trạng thái sau khi VNPay gửi IPN thật. Với đơn cọc còn dư nợ, kết quả kỳ vọng là đã thanh toán một phần.

Đối chiếu log HTTP backend sau giao dịch. Trình duyệt gọi `/api/payment/vnpay-return` để xem kết quả. VNPay gọi `/api/payment/vnpay-ipn` để xác nhận giao dịch. Nếu thiếu lượt gọi IPN, kiểm tra URL đã đăng ký cho đúng mã merchant. Nút **Kiểm tra trạng thái VNPay** sẽ truy vấn QueryDR từ backend và chỉ ghi nhận thanh toán khi phản hồi có chữ ký hợp lệ, đúng mã merchant, giao dịch và số tiền.
4. Khi đã bật RAG, lập chỉ mục và thử hỏi bằng tên chính xác của sản phẩm mẫu, sau đó hỏi theo nhu cầu. Đối chiếu giá và nguồn sản phẩm trên giao diện.

Khi cập nhật code, lấy phiên bản mới của cả hai repo rồi chạy lại `up -d --build` như trên. Volume giữ dữ liệu MySQL và Qdrant qua các lần rebuild. Sao lưu MySQL trước khi cập nhật phiên bản làm thay đổi schema. Staging hiện dùng Hibernate `update` để tạo và cập nhật bảng, phù hợp cho cơ sở dữ liệu demo tách riêng.

## 5. Chạy trên máy chủ miễn phí

Nếu cần link hoạt động khi máy cá nhân tắt, tạo một VM Oracle Cloud đủ điều kiện **Always Free**, dùng Ubuntu ARM và máy `VM.Standard.A1.Flex`. Chỉ chọn cấu hình và dung lượng nằm trong giới hạn Always Free của tài khoản. Oracle có thể thiếu máy ở vùng đã chọn hoặc thu hồi máy miễn phí không hoạt động theo chính sách của họ. [Oracle Always Free](https://docs.oracle.com/en-us/iaas/Content/FreeTier/freetier_topic-Always_Free_Resources.htm)

Nếu đã có tên miền, áp dụng các bước 1–4 trên VM. Nếu dùng URL ngrok miễn phí, chạy cả Docker và ngrok trên VM. Người xem dùng URL HTTPS của ngrok, còn Caddy nhận kết nối HTTP qua loopback của VM. Trang cảnh báo của ngrok có thể xuất hiện ở lượt truy cập đầu tiên. [Giới hạn ngrok Free](https://ngrok.com/docs/pricing-limits/free-plan-limits)

Tạo `.env.demo` từ `deploy/.env.example` và đặt `PUBLIC_ORIGIN` bằng URL HTTPS ngrok. Từ thư mục backend, dùng tên project riêng để Docker tạo database và volume độc lập với môi trường khác.

```bash
docker compose -p hobbystore-demo --env-file .env.demo -f compose.staging.yml -f deploy/compose.ngrok.yml up -d --build
```

Nếu có file danh mục demo đã được kiểm tra tương thích với các bảng hiện tại, nhập file **một lần** vào database demo sau khi backend khởi động và tạo bảng. Đặt file SQL ngoài thư mục repo và dùng đường dẫn thực tới file.

```bash
docker compose -p hobbystore-demo --env-file .env.demo -f compose.staging.yml -f deploy/compose.ngrok.yml exec -T db \
  sh -c 'MYSQL_PWD="$MYSQL_PASSWORD" mysql --default-character-set=utf8mb4 -u hobbystore hobbystore' \
  < /path/to/hobbystore-demo-catalog.sql
```

Kiểm tra `http://localhost:8088` ngay trên máy chạy Docker. Sau khi có dữ liệu demo, trỏ ngrok đến cổng `8088` để website, API và WebSocket dùng chung một URL.

```bash
ngrok http 8088
```

Với VM dùng để gửi link trước phỏng vấn, cài ngrok thành dịch vụ nền để tunnel tiếp tục chạy sau khi thoát SSH. Nếu đang dùng chính địa chỉ ngrok đó cho callback VNPay của môi trường phát triển, chuyển tunnel sau khi các lượt thanh toán thử cũ đã hoàn tất. Kiểm tra giao dịch Sandbox mới được ghi nhận vào đúng database demo trước khi gửi link. [Chạy ngrok dưới dạng dịch vụ](https://ngrok.com/docs/agent/cli#ngrok-service)

## 6. Gửi email trên Railway Free hoặc Trial

Railway chặn SMTP trên gói Free và Trial. Dịch vụ `api` có thể gửi email giao dịch qua HTTPS bằng Brevo. [Giới hạn mạng Railway](https://docs.railway.com/networking/outbound-networking) · [Brevo Free](https://help.brevo.com/hc/en-us/articles/208589409-About-Brevo-s-pricing-plans)

1. Xác minh địa chỉ gửi trong **Brevo → Settings → Senders, Domains, IPs → Senders**. [Xác minh người gửi](https://help.brevo.com/hc/en-us/articles/208836149-Create-a-new-sender-From-name-and-From-email)
2. Tạo API key có quyền gửi email giao dịch, rồi lưu trong **Railway → api → Variables** với tên `BREVO_API_KEY`. Đặt `MAIL_FROM` bằng địa chỉ vừa xác minh và `MAIL_PROVIDER=brevo`. [Tạo API key](https://help.brevo.com/hc/en-us/articles/40159485019794-Create-and-manage-your-API-keys)
3. Deploy lại API. Dùng một địa chỉ thử nghiệm để kiểm tra thư OTP thực sự đến hộp thư và mã đó có thể đăng ký tài khoản. Nếu chưa có cấu hình Brevo, đặt `MAIL_PROVIDER=disabled` để màn hình báo lỗi ngay khi người dùng yêu cầu OTP.
