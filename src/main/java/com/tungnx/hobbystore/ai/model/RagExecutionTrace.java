package com.tungnx.hobbystore.ai.model;

public record RagExecutionTrace(
        RagAnswer answer,
        RetrievedContext context,
        long latencyMilliseconds) {
}
