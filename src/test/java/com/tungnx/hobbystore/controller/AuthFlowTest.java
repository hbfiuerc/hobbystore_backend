package com.tungnx.hobbystore.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.repository.UserRepository;
import com.tungnx.hobbystore.service.EmailService;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AuthFlowTest {

    private static final String USERNAME = "auth-flow-user";
    private static final String EMAIL = "auth-flow@example.test";
    private static final String PASSWORD = "ValidPassword1!";
    private static final String PHONE = "0900000123";

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UserRepository userRepository;

    @MockitoBean
    private EmailService emailService;

    @Test
    void registrationAllowsCorrectingPasswordAndOtpAndThenLoggingIn() throws Exception {
        String otp = requestRegistrationOtp();
        submitRegistration("short", otp).andExpect(status().isBadRequest());
        submitRegistration(PASSWORD, wrongCode(otp)).andExpect(status().isBadRequest());
        submitRegistration(PASSWORD, otp).andExpect(status().isOk());

        var response = login("  AUTH-FLOW@EXAMPLE.TEST ", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andReturn().getResponse();
        String token = json.readTree(response.getContentAsString()).get("token").asText();
        mvc.perform(get("/api/users/profile").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(EMAIL));

        login(USERNAME, PASSWORD).andExpect(status().isOk());
        login(EMAIL, "WrongPassword1!").andExpect(status().isUnauthorized());
        login(PHONE, PASSWORD).andExpect(status().isUnauthorized());
    }

    @Test
    void sendsRecoveryOtpForLegacyEmailAndLetsCustomerCorrectTheirInput() throws Exception {
        submitRegistration(PASSWORD, requestRegistrationOtp()).andExpect(status().isOk());
        var user = userRepository.findByUsername(USERNAME).orElseThrow();
        String storedEmail = "Auth-Flow@Example.Test";
        user.setEmail(storedEmail);
        userRepository.flush();

        submit("/forgot-password", Map.of("email", EMAIL)).andExpect(status().isOk());
        var sent = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetOtpEmail(eq(storedEmail), sent.capture());

        String otp = sent.getValue();
        String newPassword = "ChangedPassword2!";
        submitPasswordReset("short", otp).andExpect(status().isBadRequest());
        submitPasswordReset(newPassword, wrongCode(otp)).andExpect(status().isBadRequest());
        submitPasswordReset(newPassword, otp).andExpect(status().isOk());
        submitPasswordReset(PASSWORD, otp).andExpect(status().isBadRequest());

        login(EMAIL, PASSWORD).andExpect(status().isUnauthorized());
        login(EMAIL, newPassword).andExpect(status().isOk());
    }

    @Test
    void recoveryForUnknownEmailDoesNotSendMail() throws Exception {
        submit("/forgot-password", Map.of("email", "not-a-customer@example.test"))
                .andExpect(status().isOk());
        verifyNoInteractions(emailService);
    }

    private String requestRegistrationOtp() throws Exception {
        submit("/send-otp", Map.of("email", EMAIL)).andExpect(status().isOk());
        var sent = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtpEmail(eq(EMAIL), sent.capture());
        return sent.getValue();
    }

    private ResultActions submitRegistration(String password, String otp) throws Exception {
        return submit("/register", Map.of("username", USERNAME, "email", EMAIL,
                "fullName", "Auth Test", "phoneNumber", PHONE, "password", password, "otp", otp));
    }

    private ResultActions submitPasswordReset(String newPassword, String otp) throws Exception {
        return submit("/reset-password", Map.of("email", EMAIL, "newPassword", newPassword, "otp", otp));
    }

    private ResultActions login(String identifier, String password) throws Exception {
        return submit("/login", Map.of("username", identifier, "password", password));
    }

    private ResultActions submit(String endpoint, Map<String, String> body) throws Exception {
        return mvc.perform(post("/api/auth" + endpoint).contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(body)));
    }

    private String wrongCode(String otp) {
        return otp.equals("000000") ? "000001" : "000000";
    }
}
