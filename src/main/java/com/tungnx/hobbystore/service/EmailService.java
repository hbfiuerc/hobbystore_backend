package com.tungnx.hobbystore.service;

import java.util.Objects;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;

@Service
public class EmailService {

    private static final Logger log = LoggerFactory.getLogger(EmailService.class);

    private final EmailDelivery delivery;
    private final String frontendOrigin;

    public EmailService(EmailDelivery delivery, @Value("${app.frontend-origin}") String frontendOrigin) {
        this.delivery = delivery;
        this.frontendOrigin = frontendOrigin;
    }

    @Async
    public void sendOrderConfirmation(String toEmail, Order order) {
        try {
            java.text.DecimalFormat formatter = new java.text.DecimalFormat("###,###,### đ");

            
            StringBuilder html = new StringBuilder();
            html.append("<!DOCTYPE html><html><head><style>")
                .append("body { font-family: Arial, sans-serif; background-color: #f4f4f4; margin: 0; padding: 20px; color: #333; }")
                .append(".container { max-width: 600px; margin: 0 auto; background-color: #ffffff; border-radius: 8px; overflow: hidden; box-shadow: 0 4px 10px rgba(0,0,0,0.1); }")
                .append(".header { background-color: #d9232d; color: #ffffff; text-align: center; padding: 20px; }")
                .append(".header h1 { margin: 0; font-size: 24px; letter-spacing: 1px; }")
                .append(".header p { margin: 5px 0 0 0; font-size: 14px; opacity: 0.9; }")
                .append(".content { padding: 30px; }")
                .append(".order-info { background-color: #f9f9f9; padding: 15px; border-radius: 6px; margin-bottom: 20px; border-left: 4px solid #d9232d; }")
                .append(".order-info p { margin: 5px 0; font-size: 14px; }")
                .append(".product-table { width: 100%; border-collapse: collapse; margin-bottom: 20px; }")
                .append(".product-table th { background-color: #f0f0f0; padding: 10px; text-align: left; font-size: 14px; border-bottom: 2px solid #ddd; }")
                .append(".product-table td { padding: 10px; border-bottom: 1px solid #eee; font-size: 14px; }")
                .append(".summary-box { border-top: 2px solid #ddd; padding-top: 15px; text-align: right; }")
                .append(".summary-row { margin-bottom: 8px; font-size: 14px; }")
                .append(".total-row { font-size: 18px; font-weight: bold; color: #d9232d; margin-top: 15px; }")
                .append(".footer { background-color: #f4f4f4; text-align: center; padding: 20px; font-size: 12px; color: #777; border-top: 1px solid #ddd; }")
                .append("</style></head><body>");

            html.append("<div class='container'>");
            
            html.append("<div class='header'>")
                .append("<h1>SHUMINATSU</h1>")
                .append("<p>Mô Hình & Đồ Chơi Nhật Bản</p>")
                .append("</div>");

            html.append("<div class='content'>")
                .append("<h2 style='color:#d9232d; font-size:18px; text-align:center;'>CẢM ƠN BẠN ĐÃ ĐẶT HÀNG!</h2>")
                .append("<p style='text-align:center; font-size:14px; color:#555;'>ご注文ありがとうございます</p>")
                .append("<p>Chào <b>").append(HtmlUtils.htmlEscape(Objects.toString(order.getRecipientName(), ""))).append("</b>,</p>")
                .append("<p>Shuminatsu đã nhận được yêu cầu đặt hàng của bạn. Dưới đây là thông tin chi tiết:</p>")
                
                .append("<div class='order-info'>")
                .append("<p><b>Mã đơn hàng:</b> #").append(order.getId()).append("</p>")
                .append("<p><b>Ngày đặt:</b> ").append(order.getCreatedAt().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))).append("</p>")
                .append("<p><b>Thanh toán:</b> ").append(order.getPaymentMethod()).append("</p>")
                .append("<p><b>Giao đến:</b> ").append(HtmlUtils.htmlEscape(Objects.toString(order.getShippingAddress(), ""))).append("</p>")
                .append("</div>");

            html.append("<table class='product-table'>")
                .append("<tr><th>Sản phẩm</th><th style='text-align:center;'>SL</th><th style='text-align:right;'>Đơn giá</th><th style='text-align:right;'>Thành tiền</th></tr>");

            for (OrderItem item : order.getItems()) {
                java.math.BigDecimal itemPrice = item.getPriceAtPurchase() != null ? item.getPriceAtPurchase() : java.math.BigDecimal.ZERO;
                long itemTotal = itemPrice.longValue() * item.getQuantity();
                
                html.append("<tr>")
                    .append("<td>").append(HtmlUtils.htmlEscape(Objects.toString(item.getProductNameSnapshot(), ""))).append("</td>")
                    .append("<td style='text-align:center;'>").append(item.getQuantity()).append("</td>")
                    .append("<td style='text-align:right;'>").append(formatter.format(itemPrice)).append("</td>")
                    .append("<td style='text-align:right;'><b>").append(formatter.format(itemTotal)).append("</b></td>")
                    .append("</tr>");
            }
            html.append("</table>");

            java.math.BigDecimal paid = order.getPaidAmount() != null ? order.getPaidAmount() : java.math.BigDecimal.ZERO;
            java.math.BigDecimal finalAmount = order.getFinalAmount() != null ? order.getFinalAmount() : java.math.BigDecimal.ZERO;
            java.math.BigDecimal remaining = order.getRemainingAmount() != null ? order.getRemainingAmount() : finalAmount.subtract(paid);

            html.append("<div class='summary-box'>")
                .append("<div class='summary-row'>Tổng giá trị đơn hàng: <b>").append(formatter.format(finalAmount)).append("</b></div>")
                .append("<div class='summary-row'>Phí vận chuyển: <b>Miễn phí</b></div>");

            if (paid.compareTo(finalAmount) >= 0) {
                html.append("<div class='total-row' style='color:#28a745;'>ĐÃ THANH TOÁN 100%</div>");
            } else if (paid.compareTo(java.math.BigDecimal.ZERO) > 0) {
                html.append("<div class='summary-row' style='color:#0d6efd;'>Khách đã cọc: <b>- ").append(formatter.format(paid)).append("</b></div>")
                    .append("<div class='total-row'>SỐ TIỀN CẦN THU THÊM (COD): ").append(formatter.format(remaining)).append("</div>");
            } else {
                html.append("<div class='total-row'>TỔNG CẦN THU (COD): ").append(formatter.format(finalAmount)).append("</div>");
            }
            html.append("</div>");

            html.append("</div>");

            html.append("<div class='footer'>")
                .append("<p>Nếu có bất kỳ thắc mắc nào, vui lòng liên hệ Hotline: 0988.917.360 hoặc truy cập website shuminatsu.vn.</p>")
                .append("<p><i>Lưu ý: Đối với hàng Pre-order, hệ thống sẽ tự động gửi email thông báo khi hàng về đến kho Việt Nam.</i></p>")
                .append("</div>")
                .append("</div>")
                .append("</body></html>");

            String subject = "Xác nhận đơn hàng / ご注文の確認 #" + order.getId() + " - SHUMINATSU";
            delivery.sendHtml(toEmail, subject, html.toString());
        } catch (MailException ex) {
            log.warn("Không thể gửi email xác nhận đơn hàng ID {} ({})", order.getId(), ex.getClass().getSimpleName());
        }
    }

    public void sendOtpEmail(String toEmail, String otp) {
        delivery.sendText(toEmail, "Mã xác thực đăng ký tài khoản - JP Shuminatsu", """
                Chào bạn,

                Mã xác thực đăng ký tài khoản của bạn là: %s

                Mã có hiệu lực trong 5 phút. Vui lòng không chia sẻ mã này.

                Trân trọng,
                Đội ngũ JP Shuminatsu
                """.formatted(otp));
    }

    public void sendPasswordResetOtpEmail(String toEmail, String otp) {
        delivery.sendText(toEmail, "Mã xác thực lấy lại mật khẩu - JP Shuminatsu", """
                Chào bạn,

                Mã xác thực đặt lại mật khẩu của bạn là: %s

                Mã có hiệu lực trong 5 phút. Nếu bạn không yêu cầu đặt lại mật khẩu, hãy bỏ qua email này.

                Trân trọng,
                Đội ngũ JP Shuminatsu
                """.formatted(otp));
    }

    public void sendProductAvailability(String toEmail, Long productId, String name, boolean preorder, String language) {
        String productUrl = frontendOrigin.replaceFirst("/+$", "") + "/products/" + productId;
        boolean japanese = "ja".equals(language);
        String subject = japanese
                ? (preorder ? "予約受付を開始しました" : "商品が入荷しました")
                : (preorder ? "Sản phẩm đã mở đặt trước" : "Sản phẩm đã có hàng");
        String message = japanese
                ? "%s をご注文いただけるようになりました。商品ページをご確認ください。%n%n%s".formatted(name, productUrl)
                : "Bạn đã có thể đặt mua %s. Xem tình trạng và đặt hàng tại trang sản phẩm.%n%n%s".formatted(name, productUrl);
        delivery.sendText(toEmail, subject + " - JP Shuminatsu", message);
    }

    public void sendCartReminder(String toEmail, String fullName) {
        StringBuilder html = new StringBuilder();
        html.append("<!DOCTYPE html><html><head><style>")
            .append("body { font-family: 'Segoe UI', Tahoma, Geneva, Verdana, sans-serif; background-color: #f4f4f4; margin: 0; padding: 20px; color: #333; }")
            .append(".container { max-width: 600px; margin: 0 auto; background-color: #ffffff; border-radius: 12px; overflow: hidden; box-shadow: 0 4px 15px rgba(0,0,0,0.1); border-top: 6px solid #d9232d; }")
            .append(".header { background-color: #ffffff; text-align: center; padding: 25px; border-bottom: 1px solid #eee; }")
            .append(".header h1 { color: #d9232d; margin: 0; font-size: 28px; letter-spacing: 2px; }")
            .append(".content { padding: 40px 30px; text-align: center; }")
            .append(".content h2 { color: #222; margin-bottom: 20px; font-size: 22px; }")
            .append(".content p { line-height: 1.6; color: #555; font-size: 15px; margin-bottom: 30px; }")
            .append(".btn { background-color: #d9232d; color: #ffffff !important; padding: 15px 35px; text-decoration: none; border-radius: 30px; font-weight: bold; display: inline-block; transition: background 0.3s; box-shadow: 0 4px 10px rgba(217, 35, 45, 0.3); }")
            .append(".footer { background-color: #f9f9f9; text-align: center; padding: 25px; font-size: 12px; color: #888; border-top: 1px solid #eee; }")
            .append(".footer p { margin: 5px 0; }")
            .append("</style></head><body>");

        html.append("<div class='container'>")
            .append("<div class='header'>")
            .append("<h1>SHUMINATSU</h1>")
            .append("<p style='margin:5px 0 0 0; color:#888; font-size:12px; text-transform:uppercase;'>Hobby & Figures Store</p>")
            .append("</div>")
            .append("<div class='content'>")
            .append("<h2>Đừng để các mô hình chờ đợi bạn lâu quá! 🧸</h2>")
            .append("<p>Chào <b>").append(HtmlUtils.htmlEscape(Objects.toString(fullName, "bạn"))).append("</b>,</p>")
            .append("<p>Shuminatsu nhận thấy bạn đã thêm một số sản phẩm tuyệt vời vào giỏ hàng nhưng chưa hoàn tất thanh toán.<br>")
            .append("Các sản phẩm mô hình thường hết hàng rất nhanh, hãy quay lại kiểm tra ngay để không bỏ lỡ nhé!</p>")
            .append("<a href='").append(HtmlUtils.htmlEscape(frontendOrigin.replaceFirst("/+$", "")))
            .append("/cart' class='btn'>QUAY LẠI GIỎ HÀNG NGAY</a>")
            .append("</div>")
            .append("<div class='footer'>")
            .append("<p><b>SHUMINATSU - Mô Hình & Đồ Chơi Nhật Bản</b></p>")
            .append("<p>Hotline: 0988.917.360 | Website: shuminatsu.vn</p>")
            .append("<p>© 2026 Shuminatsu. All rights reserved.</p>")
            .append("</div>")
            .append("</div>")
            .append("</body></html>");

        delivery.sendHtml(toEmail, "Bạn quên gì đó trong giỏ hàng kìa! 🛒 - SHUMINATSU", html.toString());
    }
}
