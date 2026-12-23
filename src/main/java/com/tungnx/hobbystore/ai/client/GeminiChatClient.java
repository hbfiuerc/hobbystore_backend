package com.tungnx.hobbystore.ai.client;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.databind.JsonNode;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;

@Component
public class GeminiChatClient implements ChatModelClient {

    private final RagProperties properties;
    private final RestClient restClient;

    public GeminiChatClient(RagProperties properties) {
        this.properties = properties;
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMilliseconds()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMilliseconds()));
        this.restClient = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com")
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    public String generate(String prompt) {
        return generateWithConfig(prompt, Map.of(
                "temperature", 0.2,
                "maxOutputTokens", 900));
    }

    @Override
    public String generateJson(String prompt, Map<String, Object> jsonSchema) {
        return generateWithConfig(prompt, Map.of(
                "temperature", 0.0,
                "maxOutputTokens", 500,
                "responseMimeType", "application/json",
                "responseJsonSchema", jsonSchema));
    }

    private String generateWithConfig(String prompt, Map<String, Object> generationConfig) {
        if (!StringUtils.hasText(properties.getGeminiApiKey())) {
            throw new RagUnavailableException("Chưa cấu hình GEMINI_API_KEY");
        }
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of(
                        "role", "user",
                        "parts", List.of(Map.of("text", prompt)))),
                "generationConfig", generationConfig);
        try {
            JsonNode response = restClient.post()
                    .uri("/v1beta/models/{model}:generateContent", properties.getChatModel())
                    .header("x-goog-api-key", properties.getGeminiApiKey())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            String text = response == null ? "" : response
                    .path("candidates").path(0).path("content").path("parts").path(0).path("text").asText();
            if (!StringUtils.hasText(text)) {
                throw new RagUnavailableException("Gemini không trả về nội dung");
            }
            return text.trim();
        } catch (RagUnavailableException ex) {
            throw ex;
        } catch (RuntimeException ex) {
            throw new RagUnavailableException("Không thể gọi Gemini chat model", ex);
        }
    }
}
