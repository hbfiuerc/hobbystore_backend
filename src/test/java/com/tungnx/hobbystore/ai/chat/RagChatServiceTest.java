package com.tungnx.hobbystore.ai.chat;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.tungnx.hobbystore.ai.client.ChatModelClient;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.model.RagSource;
import com.tungnx.hobbystore.ai.model.RetrievedContext;
import com.tungnx.hobbystore.ai.retrieval.RagRetriever;

@ExtendWith(MockitoExtension.class)
class RagChatServiceTest {

    @Mock private RagRetriever retriever;
    @Mock private ChatModelClient chatModelClient;

    private RagChatService service;

    @BeforeEach
    void setUp() {
        RagProperties properties = new RagProperties();
        properties.setEnabled(true);
        service = new RagChatService(retriever, chatModelClient, properties);
    }

    @Test
    void returnsGroundedAnswerAndSources() {
        RagSource source = new RagSource("SP-10", 10L, "RX-78-2", "/products/10", 0.91);
        when(retriever.retrieve("RX-78-2 còn hàng không?"))
                .thenReturn(new RetrievedContext("[SP-10]\nTồn kho hiện tại: 3", List.of(source)));
        when(chatModelClient.generate(contains("[SP-10]")))
                .thenReturn("RX-78-2 hiện còn 3 sản phẩm [SP-10].");

        var answer = service.answer("RX-78-2 còn hàng không?", List.of());

        assertThat(answer.grounded()).isTrue();
        assertThat(answer.sources()).containsExactly(source);
        assertThat(answer.reply()).contains("[SP-10]");
    }

    @Test
    void doesNotCallModelWhenRetrievalHasNoReliableContext() {
        when(retriever.retrieve("Chính sách ngoài dữ liệu"))
                .thenReturn(new RetrievedContext("", List.of()));

        var answer = service.answer("Chính sách ngoài dữ liệu", List.of());

        assertThat(answer.grounded()).isFalse();
        verifyNoInteractions(chatModelClient);
    }
}
