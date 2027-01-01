package com.tungnx.hobbystore.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpServer;

class EmailDeliveryTest {

    @Test
    void sendsTextMailThroughBrevoWithoutUsingSmtp() throws IOException {
        var requestBody = new AtomicReference<String>();
        var apiKey = new AtomicReference<String>();
        var smtp = mock(JavaMailSender.class);
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            server.createContext("/v3/smtp/email", exchange -> {
                apiKey.set(exchange.getRequestHeaders().getFirst("api-key"));
                requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
                exchange.sendResponseHeaders(201, -1);
                exchange.close();
            });
            server.start();

            var mailer = createBrevoMailer(smtp, server);
            mailer.sendText("customer@example.com", "Mã đăng ký", "Mã OTP: 123456 <demo>");

            var payload = new ObjectMapper().readTree(requestBody.get());
            assertThat(apiKey.get()).isEqualTo("fake-api-key");
            assertThat(payload.at("/sender/email").asText()).isEqualTo("sender@example.test");
            assertThat(payload.at("/to/0/email").asText()).isEqualTo("customer@example.com");
            assertThat(payload.at("/subject").asText()).isEqualTo("Mã đăng ký");
            assertThat(payload.at("/textContent").asText()).isEqualTo("Mã OTP: 123456 <demo>");
            assertThat(payload.at("/htmlContent").asText()).contains("123456 &lt;demo&gt;");
            verifyNoInteractions(smtp);
        } finally {
            server.stop(0);
        }
    }

    @Test
    void reportsRejectedEmailWithoutReturningTheProviderResponse() throws IOException {
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        try {
            server.createContext("/v3/smtp/email", exchange -> {
                byte[] response = "provider-only information".getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(401, response.length);
                exchange.getResponseBody().write(response);
                exchange.close();
            });
            server.start();

            var mailer = createBrevoMailer(mock(JavaMailSender.class), server);

            assertThatThrownBy(() -> mailer.sendText("customer@example.com", "OTP", "Test"))
                    .isInstanceOf(MailSendException.class)
                    .hasMessage("Brevo did not accept the email");
        } finally {
            server.stop(0);
        }
    }

    private EmailDelivery createBrevoMailer(JavaMailSender smtp, HttpServer server) {
        String baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        return new EmailDelivery(smtp, "brevo", "sender@example.test", "", "fake-api-key", baseUrl);
    }
}
