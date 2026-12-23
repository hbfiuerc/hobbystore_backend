package com.tungnx.hobbystore.ai.ingestion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class TextChunkerTest {

    private final TextChunker chunker = new TextChunker();

    @Test
    void splitsLongTextWithoutExceedingConfiguredSize() {
        String text = "Gundam chính hãng với nhiều chi tiết và phụ kiện. ".repeat(30);

        var chunks = chunker.chunk(text, 240, 40);

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks).allSatisfy(chunk -> {
            assertThat(chunk).isNotBlank();
            assertThat(chunk.length()).isLessThanOrEqualTo(240);
        });
    }

    @Test
    void keepsShortTextAsSingleChunk() {
        assertThat(chunker.chunk("Mô hình có sẵn trong kho", 200, 30))
                .containsExactly("Mô hình có sẵn trong kho");
    }
}
