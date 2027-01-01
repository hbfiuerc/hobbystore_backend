package com.tungnx.hobbystore.service;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.exception.BadRequestException;

@Service
public class OtpService {

    private static final Duration OTP_LIFETIME = Duration.ofMinutes(5);
    private static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    private static final int MAX_ATTEMPTS = 5;

    private final SecureRandom secureRandom = new SecureRandom();
    private final Map<OtpKey, OtpEntry> otpStorage = new ConcurrentHashMap<>();

    public String generateOtp(String email, OtpPurpose purpose) {
        OtpKey key = new OtpKey(normalizeEmail(email), purpose);
        Instant now = Instant.now();
        OtpEntry current = otpStorage.get(key);
        if (current != null && now.isBefore(current.createdAt().plus(RESEND_COOLDOWN))) {
            throw new BadRequestException("Vui lòng chờ 60 giây trước khi yêu cầu mã mới");
        }

        String otp = String.format("%06d", secureRandom.nextInt(1_000_000));
        otpStorage.put(key, new OtpEntry(otp, now, now.plus(OTP_LIFETIME), 0));
        removeExpiredEntries(now);
        return otp;
    }

    public void discardUnsentOtp(String email, String otp, OtpPurpose purpose) {
        OtpKey key = new OtpKey(normalizeEmail(email), purpose);
        otpStorage.computeIfPresent(key, (ignored, entry) -> entry.value().equals(otp) ? null : entry);
    }

    public boolean validateOtp(String email, String otp, OtpPurpose purpose) {
        OtpKey key = new OtpKey(normalizeEmail(email), purpose);
        OtpEntry entry = otpStorage.get(key);
        Instant now = Instant.now();
        if (entry == null || now.isAfter(entry.expiresAt()) || entry.attempts() >= MAX_ATTEMPTS) {
            otpStorage.remove(key);
            return false;
        }
        if (entry.value().equals(otp)) {
            otpStorage.remove(key);
            return true;
        }

        int attempts = entry.attempts() + 1;
        if (attempts >= MAX_ATTEMPTS) {
            otpStorage.remove(key);
        } else {
            otpStorage.put(key, new OtpEntry(
                    entry.value(), entry.createdAt(), entry.expiresAt(), attempts));
        }
        return false;
    }

    private void removeExpiredEntries(Instant now) {
        otpStorage.entrySet().removeIf(entry -> now.isAfter(entry.getValue().expiresAt()));
    }

    private String normalizeEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new BadRequestException("Email không được để trống");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }

    public enum OtpPurpose {
        REGISTRATION,
        PASSWORD_RESET
    }

    private record OtpKey(String email, OtpPurpose purpose) {
    }

    private record OtpEntry(
            String value,
            Instant createdAt,
            Instant expiresAt,
            int attempts) {
    }
}
