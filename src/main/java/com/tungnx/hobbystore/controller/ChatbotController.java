package com.tungnx.hobbystore.controller;

import java.util.HashMap;
import java.util.Map;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.tungnx.hobbystore.dto.ChatRequestDTO;
import com.tungnx.hobbystore.service.ChatbotService;

@RestController
@RequestMapping("/api/chat")
public class ChatbotController {

    @Autowired
    private ChatbotService chatbotService;

    @PostMapping
    public ResponseEntity<?> chatWithBot(@RequestBody ChatRequestDTO request) {
        // Truyền thêm request.getHistory() vào hàm
        String botReply = chatbotService.getChatbotResponse(request.getMessage(), request.getHistory());
        
        Map<String, String> response = new HashMap<>();
        response.put("reply", botReply);
        
        return ResponseEntity.ok(response);
    }
}