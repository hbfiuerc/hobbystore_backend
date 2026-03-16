package com.tungnx.hobbystore.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import com.tungnx.hobbystore.dto.LoginRequest;
import com.tungnx.hobbystore.dto.RegisterRequest;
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

    @PostMapping("/send-otp")
    public ResponseEntity<?> sendOtp(@RequestBody Map<String, String> request) {
        String email = request.get("email");
        if (email == null || email.isEmpty()) {
            return ResponseEntity.badRequest().body("Vui lòng cung cấp email!");
        }
        
        // Kiểm tra xem email đã bị ai dùng chưa
        if (userRepository.existsByEmail(email)) {
            return ResponseEntity.badRequest().body("Email này đã được đăng ký!");
        }

        // Tạo và gửi mã
        String otp = otpService.generateOtp(email);
        emailService.sendOtpEmail(email, otp);
        
        return ResponseEntity.ok("Mã xác thực đã được gửi đến email của bạn!");
    }

    // API Đăng ký: POST /api/auth/register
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

    // API Đăng nhập: POST /api/auth/login
    @PostMapping("/login")
    public ResponseEntity<?> loginUser(@RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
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
            
            // GỌI SANG AUTH_SERVICE ĐỂ LẤY TOKEN THẬT 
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
}