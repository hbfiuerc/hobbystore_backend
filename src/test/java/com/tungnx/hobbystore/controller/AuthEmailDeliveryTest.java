package com.tungnx.hobbystore.controller;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.mail.MailSendException;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.tungnx.hobbystore.exception.ApiExceptionHandler;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.AuthService;
import com.tungnx.hobbystore.service.EmailService;
import com.tungnx.hobbystore.service.OtpService;

class AuthEmailDeliveryTest {

    @Test
    void permitsAnImmediateRetryWhenEmailDeliveryFails() throws Exception {
        var mail = mock(EmailService.class);
        doThrow(new MailSendException("Provider unavailable")).doNothing().when(mail)
                .sendOtpEmail(eq("customer@example.test"), anyString());
        var auth = new AuthController(mock(AuthService.class), mock(UserRepository.class),
                new OtpService(), mail, "");
        var mvc = MockMvcBuilders.standaloneSetup(auth).setControllerAdvice(new ApiExceptionHandler()).build();

        var request = post("/api/auth/send-otp").contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"customer@example.test\"}");
        mvc.perform(request).andExpect(status().isServiceUnavailable())
                .andExpect(content().string("Dịch vụ gửi email đang tạm thời không khả dụng. Vui lòng thử lại sau."));
        mvc.perform(request).andExpect(status().isOk());
        mvc.perform(request).andExpect(status().isBadRequest());
    }
}
