package com.example.jaipurtravel.integration;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.BufferingClientHttpRequestFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * Calls the Hugging Face router, which uses the OpenAI-compatible chat completions format.
 * Called only from the backend — the API key is never exposed to the frontend.
 */
@Slf4j
@Component
public class HuggingFaceClient {

    private final RestTemplate restTemplate;
    private final String apiKey;
    private final String baseUrl;
    private final String model;

    public HuggingFaceClient(
            @Value("${app.huggingface.api-key:}") String apiKey,
            @Value("${app.huggingface.base-url}") String baseUrl,
            @Value("${app.huggingface.model}") String model) {
        // Own client with timeouts, so a slow AI provider can't hang the chat
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5_000);
        factory.setReadTimeout(30_000);
        // Buffering sends a Content-Length, which some gateways require
        this.restTemplate = new RestTemplate(new BufferingClientHttpRequestFactory(factory));
        this.apiKey = apiKey;
        this.baseUrl = baseUrl;
        this.model = model;
    }

    public boolean isConfigured() {
        return apiKey != null && !apiKey.isBlank();
    }

    /**
     * Sends a conversation (maps with "role" and "content") and returns the reply.
     * Returns an empty string on failure so the caller can fall back.
     */
    public String chat(List<Map<String, String>> messages) {
        if (!isConfigured()) return "";
        try {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(apiKey.trim());

            Map<String, Object> body = Map.of(
                    "model", model,
                    "messages", messages,
                    "max_tokens", 1200, // leaves room for models that reason before answering
                    "temperature", 0.4);

            ResponseEntity<Map> response = restTemplate.exchange(
                    baseUrl + "/chat/completions", HttpMethod.POST, new HttpEntity<>(body, headers), Map.class);

            if (response.getBody() != null
                    && response.getBody().get("choices") instanceof List<?> choices && !choices.isEmpty()
                    && choices.get(0) instanceof Map<?, ?> choice
                    && choice.get("message") instanceof Map<?, ?> message
                    && message.get("content") != null) {
                return message.get("content").toString().trim();
            }
            log.warn("AI response had no content");
            return "";
        } catch (Exception e) {
            log.error("AI chat call failed: {}", e.getMessage());
            return "";
        }
    }
}
