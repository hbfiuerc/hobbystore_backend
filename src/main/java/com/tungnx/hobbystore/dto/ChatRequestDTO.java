package com.tungnx.hobbystore.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
public class ChatRequestDTO {
    @NotBlank(message = "Tin nhắn không được để trống")
    @Size(max = 1000, message = "Tin nhắn không được vượt quá 1000 ký tự")
    private String message;

    @Valid
    @Size(max = 20, message = "Lịch sử hội thoại không được vượt quá 20 tin nhắn")
    private List<ChatMessageDTO> history;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ChatMessageDTO {
        @Size(max = 10)
        private String sender;

        @Size(max = 1000)
        private String text;
    }
}
