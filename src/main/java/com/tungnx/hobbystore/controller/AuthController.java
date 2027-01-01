package com.tungnx.hobbystore.controller;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mail.MailException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import com.tungnx.hobbystore.dto.LoginRequest;
import com.tungnx.hobbystore.dto.RegisterRequest;
import com.tungnx.hobbystore.dto.ResetPasswordRequest;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.AuthService;
import com.tungnx.hobbystore.service.AuthService.GoogleLoginResult;
import com.tungnx.hobbystore.service.EmailService;
import com.tungnx.hobbystore.service.OtpService;
import com.tungnx.hobbystore.service.OtpService.OtpPurpose;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final UserRepository userRepository;
    private final OtpService otpService;
    private final EmailService emailService;
    private final String googleClientId;
    private final RestTemplate restTemplate = new RestTemplate();

    public AuthController(
            AuthService authService,
            UserRepository userRepository,
            OtpService otpService,
            EmailService emailService,
            @Value("${google.client-id}") String googleClientId) {
        this.authService = authService;
        this.userRepository = userRepository;
        this.otpService = otpService;
        this.emailService = emailService;
        this.googleClientId = googleClientId;
    }

    @PostMapping("/send-otp")
    public ResponseEntity<String> sendOtp(@RequestBody Map<String, String> request) {
        String email = normalizeEmail(request.get("email"));
        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("Email này đã được đăng ký");
        }
        sendOtp(email, OtpPurpose.REGISTRATION, otp -> emailService.sendOtpEmail(email, otp));
        return ResponseEntity.ok("Mã xác thực đã được gửi đến email của bạn");
    }

    @PostMapping("/register")
    public ResponseEntity<String> registerUser(@Valid @RequestBody RegisterRequest request) {
        if (!otpService.validateOtp(request.getEmail(), request.getOtp(), OtpPurpose.REGISTRATION)) {
            throw new BadRequestException("Mã xác thực không hợp lệ hoặc đã hết hạn");
        }
        return ResponseEntity.ok(authService.register(request));
    }

    @PostMapping("/login")
    public ResponseEntity<?> loginUser(@Valid @RequestBody LoginRequest request) {
        try {
            return ResponseEntity.ok(authService.login(request));
        } catch (DisabledException ex) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body("Tài khoản đã bị khóa");
        } catch (BadCredentialsException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body("Sai tài khoản hoặc mật khẩu");
        }
    }

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@RequestBody Map<String, String> payload) {
        if (!StringUtils.hasText(googleClientId)) {
            throw new IllegalStateException("GOOGLE_CLIENT_ID chưa được cấu hình");
        }
        String googleToken = payload.get("token");
        if (!StringUtils.hasText(googleToken)) {
            throw new BadRequestException("Thiếu Google ID token");
        }

        URI uri = UriComponentsBuilder.fromUriString("https://oauth2.googleapis.com/tokeninfo")
                .queryParam("id_token", googleToken)
                .build().encode().toUri();
        Map<String, Object> googleInfo;
        try {
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.getForObject(uri, Map.class);
            googleInfo = response;
        } catch (RestClientException ex) {
            throw new BadRequestException("Google token không hợp lệ");
        }
        if (googleInfo == null
                || !googleClientId.equals(googleInfo.get("aud"))
                || !"true".equalsIgnoreCase(String.valueOf(googleInfo.get("email_verified")))) {
            throw new BadRequestException("Google token không hợp lệ");
        }

        GoogleLoginResult result = authService.googleLogin(googleInfo);
        Map<String, Object> response = new LinkedHashMap<>();
        response.put("accessToken", result.accessToken());
        response.put("roles", result.roles());
        response.put("user", Map.of("username", result.username(), "email", result.email()));
        return ResponseEntity.ok(response);
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<String> forgotPassword(@RequestBody Map<String, String> request) {
        String email = normalizeEmail(request.get("email"));
        userRepository.findByEmailIgnoreCase(email).ifPresent(user ->
                sendOtp(email, OtpPurpose.PASSWORD_RESET,
                        otp -> emailService.sendPasswordResetOtpEmail(user.getEmail(), otp)));
        return ResponseEntity.ok("Nếu email tồn tại, mã xác thực sẽ được gửi đến hộp thư của bạn");
    }

    @PostMapping("/reset-password")
    public ResponseEntity<String> resetPassword(@Valid @RequestBody ResetPasswordRequest request) {
        if (!otpService.validateOtp(request.getEmail(), request.getOtp(), OtpPurpose.PASSWORD_RESET)) {
            throw new BadRequestException("Mã xác thực không hợp lệ hoặc đã hết hạn");
        }
        authService.resetPassword(request.getEmail(), request.getNewPassword());
        return ResponseEntity.ok("Đặt lại mật khẩu thành công");
    }

    private void sendOtp(String email, OtpPurpose purpose, Consumer<String> sendEmail) {
        String otp = otpService.generateOtp(email, purpose);
        try {
            sendEmail.accept(otp);
        } catch (MailException ex) {
            otpService.discardUnsentOtp(email, otp, purpose);
            throw ex;
        }
    }

    private String normalizeEmail(String email) {
        if (!StringUtils.hasText(email) || !email.contains("@")) {
            throw new BadRequestException("Email không hợp lệ");
        }
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
