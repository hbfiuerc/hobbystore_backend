package com.tungnx.hobbystore.service;

import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.HtmlUtils;

import jakarta.mail.MessagingException;

@Service
public class EmailDelivery {

    private static final Logger log = LoggerFactory.getLogger(EmailDelivery.class);
    private static final String SENDER_NAME = "JP Shuminatsu";

    private final JavaMailSender mailSender;
    private final Provider provider;
    private final String senderAddress;
    private final RestClient brevo;

    public EmailDelivery(JavaMailSender mailSender,
                         @Value("${app.mail.provider:smtp}") String provider,
                         @Value("${app.mail.from:}") String senderAddress,
                         @Value("${spring.mail.username:}") String smtpUsername,
                         @Value("${app.mail.brevo-api-key:}") String brevoApiKey,
                         @Value("${app.mail.brevo-base-url:https://api.brevo.com}") String brevoBaseUrl) {
        this.mailSender = mailSender;
        this.provider = Provider.valueOf(provider.trim().toUpperCase(Locale.ROOT));
        this.senderAddress = (StringUtils.hasText(senderAddress) ? senderAddress : smtpUsername).trim();

        if (this.provider == Provider.BREVO) {
            if (!StringUtils.hasText(brevoApiKey) || !StringUtils.hasText(senderAddress)) {
                throw new IllegalStateException("BREVO_API_KEY and MAIL_FROM are required when MAIL_PROVIDER=brevo");
            }
            var requestFactory = new SimpleClientHttpRequestFactory();
            requestFactory.setConnectTimeout(Duration.ofSeconds(5));
            requestFactory.setReadTimeout(Duration.ofSeconds(8));
            brevo = RestClient.builder()
                    .baseUrl(brevoBaseUrl)
                    .requestFactory(requestFactory)
                    .defaultHeader("api-key", brevoApiKey.trim())
                    .build();
        } else {
            brevo = null;
        }
    }

    public void sendText(String to, String subject, String body) {
        send(to, subject, body, false);
    }

    public void sendHtml(String to, String subject, String body) {
        send(to, subject, body, true);
    }

    private void send(String to, String subject, String body, boolean html) {
        switch (provider) {
            case SMTP -> sendSmtp(to, subject, body, html);
            case BREVO -> sendBrevo(to, subject, body, html);
            case DISABLED -> throw new MailSendException("Email delivery is not configured");
        }
    }

    private void sendSmtp(String to, String subject, String body, boolean html) {
        if (!html) {
            var message = new SimpleMailMessage();
            if (!senderAddress.isEmpty()) message.setFrom(senderAddress);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
            return;
        }

        try {
            var message = mailSender.createMimeMessage();
            var helper = new MimeMessageHelper(message, true, "UTF-8");
            if (!senderAddress.isEmpty()) helper.setFrom(senderAddress);
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(body, true);
            mailSender.send(message);
        } catch (MessagingException ex) {
            throw new MailPreparationException("Không thể tạo email", ex);
        }
    }

    private void sendBrevo(String to, String subject, String body, boolean html) {
        if (to.trim().toLowerCase(Locale.ROOT).endsWith(".test")) {
            throw new MailSendException("Test addresses cannot receive internet email");
        }

        Map<String, Object> message = new HashMap<>();
        message.put("sender", Map.of("email", senderAddress, "name", SENDER_NAME));
        message.put("to", List.of(Map.of("email", to)));
        message.put("subject", subject);
        message.put("htmlContent", html ? body : "<pre style=\"white-space:pre-wrap\">" + HtmlUtils.htmlEscape(body) + "</pre>");
        if (!html) message.put("textContent", body);

        try {
            brevo.post().uri("/v3/smtp/email")
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(message)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            log.warn("Brevo rejected a transactional email with HTTP {}", ex.getStatusCode().value());
            throw new MailSendException("Brevo did not accept the email");
        } catch (RestClientException ex) {
            log.warn("Could not reach Brevo to deliver a transactional email");
            throw new MailSendException("Could not reach Brevo");
        }
    }

    private enum Provider { SMTP, BREVO, DISABLED }
}
