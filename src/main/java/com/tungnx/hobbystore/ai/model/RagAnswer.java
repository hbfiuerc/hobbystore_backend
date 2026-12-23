package com.tungnx.hobbystore.ai.model;

import java.util.List;

public record RagAnswer(String reply, List<RagSource> sources, boolean grounded) {
}
