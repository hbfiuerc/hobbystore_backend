package com.tungnx.hobbystore.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.ai.chat.RagChatService;
import com.tungnx.hobbystore.dto.ChatRequestDTO;

import jakarta.validation.Valid;

@RestController
@RequestMapping("/api/chat")
public class ChatbotController {

    private final RagChatService ragChatService;

    public ChatbotController(RagChatService ragChatService) {
        this.ragChatService = ragChatService;
    }

    @PostMapping
    public ResponseEntity<?> chatWithBot(@Valid @RequestBody ChatRequestDTO request) {
        return ResponseEntity.ok(ragChatService.answer(request.getMessage().trim(), request.getHistory()));
    }
}
