package com.tungnx.hobbystore.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.entity.Order;
import com.tungnx.hobbystore.entity.OrderItem;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;

@Service
public class EmailService {

    @Autowired
    private JavaMailSender mailSender;

    // @Async: Chạy method ở một luồng riêng biệt.
    // API đặt hàng sẽ không bị block bởi việc gửi mail.
    @Async
    public void sendOrderConfirmation(String toEmail, Order order) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            // true = multipart (cho phép gửi HTML, đính kèm file)
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            
            helper.setFrom("noreply@hobbystore.com");
            helper.setTo(toEmail);
            
            helper.setSubject("Xác nhận đơn hàng / ご注文の確認 #" + order.getId());

            // Tạo nội dung HTML
            StringBuilder htmlContent = new StringBuilder();
            htmlContent.append("<html><body>");
            htmlContent.append("<h2>Cảm ơn bạn đã đặt hàng tại Japanese Hobby Store!</h2>");
            htmlContent.append("<h3>ご注文ありがとうございます (Cảm ơn quý khách)</h3>");
            htmlContent.append("<p>Mã đơn hàng: <b>#").append(order.getId()).append("</b></p>");
            htmlContent.append("<p>Tổng tiền: <b style='color:red;'>").append(order.getFinalAmount()).append(" VND</b></p>");
            
            htmlContent.append("<table border='1' cellpadding='5' style='border-collapse: collapse;'>");
            htmlContent.append("<tr><th>Sản phẩm</th><th>Số lượng</th><th>Giá</th></tr>");
            
            for (OrderItem item : order.getItems()) {
                htmlContent.append("<tr>");
                htmlContent.append("<td>").append(item.getProductNameSnapshot()).append("</td>");
                htmlContent.append("<td>").append(item.getQuantity()).append("</td>");
                htmlContent.append("<td>").append(item.getPriceAtPurchase()).append("</td>");
                htmlContent.append("</tr>");
            }
            htmlContent.append("</table>");
            
            htmlContent.append("<br/><p>Chúng tôi sẽ sớm liên hệ để giao hàng.</p>");
            htmlContent.append("<p><i>Hàng Pre-order sẽ được cập nhật trạng thái khi về kho Việt Nam.</i></p>");
            htmlContent.append("</body></html>");

            helper.setText(htmlContent.toString(), true); // true = gửi dưới dạng HTML

            mailSender.send(message);
            System.out.println("Email sent successfully to " + toEmail);

        } catch (MessagingException e) {
            System.err.println("Failed to send email: " + e.getMessage());
        }
    }

    public void sendOtpEmail(String toEmail, String otp) {
        org.springframework.mail.SimpleMailMessage message = new org.springframework.mail.SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Mã xác thực đăng ký tài khoản - JP Shuminatsu");
        message.setText("Chào bạn,\n\nMã xác thực (OTP) để đăng ký tài khoản của bạn là: " + otp + "\n\nVui lòng không chia sẻ mã này cho bất kỳ ai.\n\nTrân trọng,\nĐội ngũ JP Shuminatsu");
        
        mailSender.send(message);
    }

    public void sendPasswordResetOtpEmail(String toEmail, String otp) {
        org.springframework.mail.SimpleMailMessage message = new org.springframework.mail.SimpleMailMessage();
        message.setTo(toEmail);
        message.setSubject("Mã xác thực lấy lại mật khẩu - JP Shuminatsu");
        message.setText("Chào bạn,\n\nBạn vừa yêu cầu đặt lại mật khẩu. Mã xác thực (OTP) của bạn là: " + otp + "\n\nNếu bạn không thực hiện yêu cầu này, vui lòng bỏ qua email này và bảo mật tài khoản của bạn.\n\nTrân trọng,\nĐội ngũ JP Shuminatsu");
        
        mailSender.send(message);
    }
}
