package com.tungnx.hobbystore.ai.evaluation.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.tungnx.hobbystore.ai.client.ChatModelClient;

@ExtendWith(MockitoExtension.class)
class GeminiRagEvaluationJudgeTest {

    @Mock
    private ChatModelClient chatModelClient;

    @Test
    void parsesStructuredScores() {
        when(chatModelClient.generateJson(contains("RX-78"), anyMap())).thenReturn("""
                {
                  "faithfulness": 0.9,
                  "answerRelevance": 0.8,
                  "completeness": 0.7,
                  "explanation": "Bám sát dữ liệu"
                }
                """);
        var judge = new GeminiRagEvaluationJudge(chatModelClient, new ObjectMapper());

        var score = judge.evaluate(
                "RX-78 còn hàng không?", "Còn 3", "Còn 3 [SP-10]", "RX-78 tồn kho 3");

        assertThat(score.faithfulness()).isEqualTo(0.9);
        assertThat(score.answerRelevance()).isEqualTo(0.8);
        assertThat(score.completeness()).isEqualTo(0.7);
        assertThat(score.explanation()).isEqualTo("Bám sát dữ liệu");
    }
}
