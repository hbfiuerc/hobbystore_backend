package com.tungnx.hobbystore.dto;

import java.util.List;
import java.util.Map;

import lombok.Data;

@Data
public class ChatRequestDTO {
    private String message;

    private List<Map<String, String>> history;


}