package com.tungnx.hobbystore.ai.evaluation.service;

public interface RagEvaluationJudge {

    JudgeScore evaluate(
            String question,
            String expectedAnswer,
            String generatedAnswer,
            String retrievedContext);

    record JudgeScore(
            double faithfulness,
            double answerRelevance,
            double completeness,
            String explanation) {
    }
}
