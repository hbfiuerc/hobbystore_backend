package com.tungnx.hobbystore.ai.ingestion;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Component;

@Component
public class TextChunker {

    private static final int DEFAULT_MAX_CHARACTERS = 1_200;
    private static final int DEFAULT_OVERLAP_CHARACTERS = 160;

    public List<String> chunk(String text) {
        return chunk(text, DEFAULT_MAX_CHARACTERS, DEFAULT_OVERLAP_CHARACTERS);
    }

    List<String> chunk(String text, int maxCharacters, int overlapCharacters) {
        if (text == null || text.isBlank()) return List.of();
        if (maxCharacters < 100 || overlapCharacters < 0 || overlapCharacters >= maxCharacters) {
            throw new IllegalArgumentException("Cấu hình chunk không hợp lệ");
        }

        String normalized = text.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= maxCharacters) return List.of(normalized);

        List<String> chunks = new ArrayList<>();
        int start = 0;
        while (start < normalized.length()) {
            int hardEnd = Math.min(start + maxCharacters, normalized.length());
            int end = hardEnd;
            if (hardEnd < normalized.length()) {
                int boundary = normalized.lastIndexOf(' ', hardEnd);
                if (boundary > start + (maxCharacters * 2 / 3)) end = boundary;
            }
            chunks.add(normalized.substring(start, end).trim());
            if (end >= normalized.length()) break;
            start = Math.max(start + 1, end - overlapCharacters);
            while (start < normalized.length() && normalized.charAt(start) == ' ') start++;
        }
        return chunks;
    }
}
