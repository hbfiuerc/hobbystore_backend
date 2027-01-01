package com.tungnx.hobbystore.config;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Locale;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.BusinessException;

@Component
public class VnPaySettings {
    private static final BigDecimal MINIMUM_AMOUNT = BigDecimal.valueOf(5_000);

    private final String terminalCode;
    private final String hashSecret;

    public VnPaySettings(
            @Value("${vnpay.tmnCode}") String terminalCode,
            @Value("${vnpay.hashSecret}") String hashSecret) {
        this.terminalCode = terminalCode.trim();
        this.hashSecret = hashSecret.trim();
    }

    public boolean isConfigured() {
        return StringUtils.hasText(terminalCode) && StringUtils.hasText(hashSecret);
    }

    public void requireConfigured() {
        if (!isConfigured()) {
            throw new BusinessException(HttpStatus.SERVICE_UNAVAILABLE,
                    "VNPay hiện chưa khả dụng. Bạn có thể chọn COD nếu đơn hàng hỗ trợ.");
        }
    }

    public String terminalCode() {
        return terminalCode;
    }

    public String hashSecret() {
        return hashSecret;
    }

    public String sign(String data) {
        try {
            Mac mac = Mac.getInstance("HmacSHA512");
            mac.init(new SecretKeySpec(hashSecret.getBytes(StandardCharsets.UTF_8), "HmacSHA512"));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException ex) {
            throw new IllegalStateException("Không thể ký dữ liệu VNPay", ex);
        }
    }

    public boolean verifies(String data, String signature) {
        return signature != null && signature.length() == 128 && MessageDigest.isEqual(
                sign(data).getBytes(StandardCharsets.US_ASCII),
                signature.toLowerCase(Locale.ROOT).getBytes(StandardCharsets.US_ASCII));
    }

    public static long toGatewayAmount(BigDecimal amount) {
        if (amount.compareTo(MINIMUM_AMOUNT) < 0) {
            throw new BadRequestException("Số tiền cần thanh toán qua VNPay tối thiểu là 5.000 đồng.");
        }
        try {
            return Math.multiplyExact(amount.longValueExact(), 100);
        } catch (ArithmeticException ex) {
            throw new BadRequestException("Số tiền thanh toán qua VNPay phải là số nguyên VND hợp lệ.");
        }
    }
}
