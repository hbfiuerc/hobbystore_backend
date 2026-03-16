package com.tungnx.hobbystore.service;

import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

@Service
public class OtpService {
    // Lưu OTP trong bộ nhớ tạm (Email -> Mã OTP)
    private Map<String, String> otpStorage = new ConcurrentHashMap<>();

    // Tạo mã ngẫu nhiên 6 số
    public String generateOtp(String email) {
        String otp = String.format("%06d", new Random().nextInt(999999));
        otpStorage.put(email, otp);
        return otp;
    }

    // Kiểm tra mã có khớp không
    public boolean validateOtp(String email, String otp) {
        String storedOtp = otpStorage.get(email);
        if (storedOtp != null && storedOtp.equals(otp)) {
            otpStorage.remove(email); // Xác thực đúng thì xóa luôn 
            return true;
        }
        return false;
    }
}