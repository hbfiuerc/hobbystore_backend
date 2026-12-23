package com.tungnx.hobbystore.ai.client;

import java.util.Map;

public interface ChatModelClient {

    String generate(String prompt);

    default String generateJson(String prompt, Map<String, Object> jsonSchema) {
        return generate(prompt);
    }
}
