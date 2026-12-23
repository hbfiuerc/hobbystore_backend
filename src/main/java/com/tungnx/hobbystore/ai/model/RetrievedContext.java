package com.tungnx.hobbystore.ai.model;

import java.util.List;

public record RetrievedContext(String text, List<RagSource> sources) {

    public boolean isEmpty() {
        return text == null || text.isBlank() || sources == null || sources.isEmpty();
    }
}
