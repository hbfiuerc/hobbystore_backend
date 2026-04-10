package com.tungnx.hobbystore.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import com.tungnx.hobbystore.dto.LoginRequest;
import com.tungnx.hobbystore.dto.RegisterRequest;
import com.tungnx.hobbystore.dto.ResetPasswordRequest;
import com.tungnx.hobbystore.entity.User;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.AuthService;
import com.tungnx.hobbystore.service.EmailService;
import com.tungnx.hobbystore.service.OtpService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private OtpService otpService;

    @Autowired
    private EmailService emailService;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        if (email == null || email.isEmpty()) {
            return ResponseEntity.badRequest().body("Vui lòng cung cấp email!");
        }
        
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body("Email này đã được đăng ký!");
        }

        String otp = otpService.generateOtp(email);
        emailService.sendOtpEmail(email, otp);
        
        return ResponseEntity.ok("Mã xác thực đã được gửi đến email của bạn!");
    }

    @PostMapping("/register")
    public ResponseEntity<?> registerUser(@RequestBody RegisterRequest request) {
        if (!otpService.validateOtp(request.getEmail(), request.getOtp())) {
            return ResponseEntity.badRequest().body("Mã xác thực không hợp lệ hoặc đã hết hạn!");
        }
        try {
            return ResponseEntity.ok(authService.register(request));
        } catch (RuntimeException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @PostMapping("/login")
public ResponseEntity<?> loginUser(@RequestBody LoginRequest request) {
    try {
        return ResponseEntity.ok(authService.login(request));
    } catch (DisabledException e) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                             .body("Tài khoản của bạn đã bị khóa. Vui lòng liên hệ Admin!");
    } catch (BadCredentialsException e) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                             .body("Sai email hoặc mật khẩu!");
    } catch (Exception e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                             .body("Lỗi hệ thống: " + e.getMessage());
    }
}

    private final String GOOGLE_CLIENT_ID = "147064644141-sl4mqfkt9r44icst2cohbhmfkr3tkoj0.apps.googleusercontent.com"; 

    @PostMapping("/google")
    public ResponseEntity<?> googleLogin(@RequestBody Map<String, String> payload) {
        String googleToken = payload.get("token");
        RestTemplate restTemplate = new RestTemplate();
        
        String url = "https://oauth2.googleapis.com/tokeninfo?id_token=" + googleToken;
        
        try {
            Map<String, Object> googleInfo = restTemplate.getForObject(url, Map.class);
            
            if (!GOOGLE_CLIENT_ID.equals(googleInfo.get("aud"))) {
                return ResponseEntity.badRequest().body("Token không hợp lệ!");
            }
            
            String realToken = authService.googleLogin(googleInfo);
            
            Map<String, Object> response = new HashMap<>();
            response.put("accessToken", realToken); 
            response.put("user", googleInfo); 
            
            return ResponseEntity.ok(response);
            
        } catch (Exception e) {
            System.err.println("Lỗi xác thực Google: " + e.getMessage());
            return ResponseEntity.badRequest().body("Lỗi kết nối với Google");
        }
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<?> forgotPassword(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        if (email == null || email.isEmpty()) {
            return ResponseEntity.badRequest().body("Vui lòng cung cấp email!");
        }

        if (!userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body("Email này chưa được đăng ký trong hệ thống!");
        }

        String otp = otpService.generateOtp(email);
        emailService.sendPasswordResetOtpEmail(email, otp);
        
        return ResponseEntity.ok("Mã xác thực đã được gửi đến email của bạn.");
    }

    @PostMapping("/reset-password")
    public ResponseEntity<?> resetPassword(@RequestBody ResetPasswordRequest request) {
        if (!otpService.validateOtp(request.getEmail(), request.getOtp())) {
            return ResponseEntity.badRequest().body("Mã xác thực không hợp lệ hoặc đã hết hạn!");
        }

        User user = userRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new RuntimeException("Không tìm thấy người dùng!"));

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        return ResponseEntity.ok("Đặt lại mật khẩu thành công!");
    }
}