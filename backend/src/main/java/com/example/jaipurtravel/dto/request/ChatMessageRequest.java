package com.example.jaipurtravel.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

@Data
public class ChatMessageRequest {
    private Long sessionId;

    @NotBlank(message = "Message is required")
    @Size(max = 1000, message = "Message must be at most 1000 characters")
    private String message;

    private String city;
    private Long contextTripId;

    // ── Optional trip-planner context from frontend ──
    private Integer days;
    private BigDecimal budget;
    private List<String> interests;
    private String travelStyle;
    private String groupType;
    private List<String> priorityInterests;

    /** Earlier messages in this conversation, oldest first, so follow-up questions make sense. */
    @Valid
    @Size(max = 20, message = "History must have at most 20 messages")
    private List<HistoryMessage> history;

    @Data
    public static class HistoryMessage {
        private String role; // "user" or "assistant"

        @Size(max = 4000, message = "History message is too long")
        private String content;
    }
}
