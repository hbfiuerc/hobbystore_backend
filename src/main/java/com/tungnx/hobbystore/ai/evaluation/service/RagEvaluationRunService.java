package com.tungnx.hobbystore.ai.evaluation.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.DoubleSummaryStatistics;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import com.tungnx.hobbystore.ai.chat.RagChatService;
import com.tungnx.hobbystore.ai.config.RagProperties;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.ResultResponse;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.RunDetail;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.RunSummary;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.StartRunRequest;
import com.tungnx.hobbystore.ai.evaluation.dto.RagEvaluationDtos.StartRunResponse;
import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationCase;
import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationResult;
import com.tungnx.hobbystore.ai.evaluation.entity.RagEvaluationRun;
import com.tungnx.hobbystore.ai.evaluation.model.RagEvaluationRunState;
import com.tungnx.hobbystore.ai.evaluation.repository.RagEvaluationCaseRepository;
import com.tungnx.hobbystore.ai.evaluation.repository.RagEvaluationResultRepository;
import com.tungnx.hobbystore.ai.evaluation.repository.RagEvaluationRunRepository;
import com.tungnx.hobbystore.ai.evaluation.service.RagEvaluationJudge.JudgeScore;
import com.tungnx.hobbystore.ai.evaluation.service.RagEvaluationMetrics.DeterministicScores;
import com.tungnx.hobbystore.ai.exception.RagUnavailableException;
import com.tungnx.hobbystore.ai.model.RagExecutionTrace;
import com.tungnx.hobbystore.exception.BadRequestException;
import com.tungnx.hobbystore.exception.NotFoundException;

@Service
public class RagEvaluationRunService {

    private final RagEvaluationCaseRepository caseRepository;
    private final RagEvaluationRunRepository runRepository;
    private final RagEvaluationResultRepository resultRepository;
    private final RagChatService ragChatService;
    private final RagEvaluationJudge judge;
    private final RagProperties properties;
    private final TaskExecutor taskExecutor;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public RagEvaluationRunService(
            RagEvaluationCaseRepository caseRepository,
            RagEvaluationRunRepository runRepository,
            RagEvaluationResultRepository resultRepository,
            RagChatService ragChatService,
            RagEvaluationJudge judge,
            RagProperties properties,
            @Qualifier("ragEvaluationExecutor") TaskExecutor taskExecutor) {
        this.caseRepository = caseRepository;
        this.runRepository = runRepository;
        this.resultRepository = resultRepository;
        this.ragChatService = ragChatService;
        this.judge = judge;
        this.properties = properties;
        this.taskExecutor = taskExecutor;
    }

    public Optional<StartRunResponse> start(StartRunRequest request) {
        if (!properties.isEnabled() || !running.compareAndSet(false, true)) return Optional.empty();
        try {
            List<RagEvaluationCase> cases = selectCases(request == null ? null : request.caseIds());
            if (cases.isEmpty()) throw new BadRequestException("Chưa có test case RAG đang bật");
            if (cases.size() > properties.getEvaluationMaxCasesPerRun()) {
                throw new BadRequestException("Mỗi lần chỉ được chạy tối đa "
                        + properties.getEvaluationMaxCasesPerRun() + " test case");
            }

            List<CaseSnapshot> snapshots = cases.stream().map(this::snapshot).toList();
            RagEvaluationRun run = new RagEvaluationRun();
            run.setState(RagEvaluationRunState.RUNNING);
            run.setStartedAt(LocalDateTime.now());
            run.setTotalCases(snapshots.size());
            run.setPassThreshold(properties.getEvaluationPassThreshold());
            run.setConfigurationSnapshot(configurationSnapshot());
            RagEvaluationRun saved = runRepository.save(run);
            try {
                taskExecutor.execute(() -> execute(saved.getId(), snapshots));
            } catch (RuntimeException ex) {
                failRun(saved.getId(), "Không thể xếp lịch đánh giá: " + safeMessage(ex));
                throw ex;
            }
            return Optional.of(new StartRunResponse(saved.getId(), snapshots.size(), saved.getState().name()));
        } catch (RuntimeException ex) {
            running.set(false);
            throw ex;
        }
    }

    public Optional<RunSummary> latest() {
        return runRepository.findFirstByOrderByStartedAtDesc().map(this::toSummary);
    }

    public List<RunSummary> recent(int limit) {
        int safeLimit = Math.max(1, Math.min(50, limit));
        return runRepository.findAllByOrderByStartedAtDesc(PageRequest.of(0, safeLimit)).stream()
                .map(this::toSummary)
                .toList();
    }

    public RunDetail detail(Long runId) {
        RagEvaluationRun run = runRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lần đánh giá RAG"));
        List<ResultResponse> results = resultRepository.findByRunIdOrderByIdAsc(runId).stream()
                .map(this::toResultResponse)
                .toList();
        return new RunDetail(toSummary(run), results);
    }

    private List<RagEvaluationCase> selectCases(List<Long> requestedIds) {
        if (requestedIds == null || requestedIds.isEmpty()) {
            return caseRepository.findByEnabledTrueOrderByIdAsc();
        }
        Set<Long> ids = requestedIds.stream()
                .filter(id -> id != null && id > 0)
                .collect(java.util.stream.Collectors.toCollection(LinkedHashSet::new));
        List<RagEvaluationCase> selected = caseRepository.findByIdInAndEnabledTrueOrderByIdAsc(ids);
        if (selected.size() != ids.size()) {
            throw new BadRequestException("Có test case không tồn tại hoặc đang bị tắt");
        }
        return selected;
    }

    private void execute(Long runId, List<CaseSnapshot> cases) {
        try {
            for (CaseSnapshot evaluationCase : cases) {
                evaluateOne(runId, evaluationCase);
                updateProgress(runId);
            }
            completeRun(runId);
        } catch (RuntimeException ex) {
            failRun(runId, safeMessage(ex));
        } finally {
            running.set(false);
        }
    }

    private void evaluateOne(Long runId, CaseSnapshot evaluationCase) {
        RagEvaluationResult result = baseResult(runId, evaluationCase);
        try {
            RagExecutionTrace trace = ragChatService.executeForEvaluation(evaluationCase.question());
            List<Long> retrievedIds = trace.answer().sources().stream()
                    .map(source -> source.productId())
                    .filter(java.util.Objects::nonNull)
                    .distinct()
                    .toList();
            result.setGeneratedAnswer(trace.answer().reply());
            result.setRetrievedProductIds(joinIds(retrievedIds));
            result.setGrounded(trace.answer().grounded());
            result.setGroundednessMatch(trace.answer().grounded() == evaluationCase.expectedGrounded());
            result.setLatencyMilliseconds(trace.latencyMilliseconds());

            DeterministicScores deterministic = RagEvaluationMetrics.calculate(
                    evaluationCase.expectedProductIds(), retrievedIds, trace.answer().reply());
            result.setRecallAtK(deterministic.recallAtK());
            result.setReciprocalRank(deterministic.reciprocalRank());
            result.setCitationPrecision(deterministic.citationPrecision());
            result.setCitationCoverage(deterministic.citationCoverage());

            JudgeScore judgeScore = null;
            try {
                judgeScore = judge.evaluate(
                        evaluationCase.question(), evaluationCase.expectedAnswer(),
                        trace.answer().reply(), trace.context().text());
                result.setFaithfulness(judgeScore.faithfulness());
                result.setAnswerRelevance(judgeScore.answerRelevance());
                result.setCompleteness(judgeScore.completeness());
                result.setJudgeExplanation(judgeScore.explanation());
            } catch (RagUnavailableException ex) {
                result.setError("Không thể chấm bằng LLM: " + safeMessage(ex));
            }

            double overall = RagEvaluationMetrics.overall(deterministic, judgeScore);
            result.setOverallScore(overall);
            result.setPassed(judgeScore != null
                    && result.isGroundednessMatch()
                    && overall >= properties.getEvaluationPassThreshold());
        } catch (RuntimeException ex) {
            result.setOverallScore(0);
            result.setPassed(false);
            result.setError("Không thể chạy test case: " + safeMessage(ex));
        }
        resultRepository.save(result);
    }

    private RagEvaluationResult baseResult(Long runId, CaseSnapshot value) {
        RagEvaluationResult result = new RagEvaluationResult();
        result.setRun(runRepository.getReferenceById(runId));
        result.setEvaluationCase(caseRepository.getReferenceById(value.id()));
        result.setCaseName(value.name());
        result.setQuestion(value.question());
        result.setExpectedAnswer(value.expectedAnswer());
        result.setExpectedProductIds(joinIds(value.expectedProductIds()));
        result.setExpectedGrounded(value.expectedGrounded());
        return result;
    }

    private void updateProgress(Long runId) {
        RagEvaluationRun run = runRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lần đánh giá RAG"));
        List<RagEvaluationResult> results = resultRepository.findByRunIdOrderByIdAsc(runId);
        run.setCompletedCases(results.size());
        run.setPassedCases((int) results.stream().filter(RagEvaluationResult::isPassed).count());
        runRepository.save(run);
    }

    private void completeRun(Long runId) {
        RagEvaluationRun run = runRepository.findById(runId)
                .orElseThrow(() -> new NotFoundException("Không tìm thấy lần đánh giá RAG"));
        List<RagEvaluationResult> results = resultRepository.findByRunIdOrderByIdAsc(runId);
        run.setCompletedCases(results.size());
        run.setPassedCases((int) results.stream().filter(RagEvaluationResult::isPassed).count());
        run.setRetrievalHitRate(mean(results, result -> result.getRecallAtK() == null
                ? null
                : result.getRecallAtK() > 0 ? 1.0 : 0.0));
        run.setMeanRecallAtK(mean(results, RagEvaluationResult::getRecallAtK));
        run.setMeanReciprocalRank(mean(results, RagEvaluationResult::getReciprocalRank));
        run.setMeanCitationPrecision(mean(results, RagEvaluationResult::getCitationPrecision));
        run.setMeanFaithfulness(mean(results, RagEvaluationResult::getFaithfulness));
        run.setMeanAnswerRelevance(mean(results, RagEvaluationResult::getAnswerRelevance));
        run.setMeanOverallScore(mean(results, RagEvaluationResult::getOverallScore));
        run.setFinishedAt(LocalDateTime.now());
        run.setState(RagEvaluationRunState.COMPLETED);
        runRepository.save(run);
    }

    private void failRun(Long runId, String error) {
        runRepository.findById(runId).ifPresent(run -> {
            run.setState(RagEvaluationRunState.FAILED);
            run.setFinishedAt(LocalDateTime.now());
            run.setError(error);
            runRepository.save(run);
        });
    }

    private Double mean(List<RagEvaluationResult> results, Function<RagEvaluationResult, Double> getter) {
        DoubleSummaryStatistics stats = results.stream()
                .map(getter)
                .filter(java.util.Objects::nonNull)
                .mapToDouble(Double::doubleValue)
                .summaryStatistics();
        return stats.getCount() == 0 ? null : stats.getAverage();
    }

    private RunSummary toSummary(RagEvaluationRun run) {
        Double passRate = run.getCompletedCases() == 0
                ? null
                : (double) run.getPassedCases() / run.getCompletedCases();
        return new RunSummary(
                run.getId(), run.getState().name(), run.getStartedAt(), run.getFinishedAt(),
                run.getTotalCases(), run.getCompletedCases(), run.getPassedCases(), passRate,
                run.getRetrievalHitRate(), run.getMeanRecallAtK(), run.getMeanReciprocalRank(),
                run.getMeanCitationPrecision(), run.getMeanFaithfulness(),
                run.getMeanAnswerRelevance(), run.getMeanOverallScore(), run.getPassThreshold(),
                run.getConfigurationSnapshot(), run.getError());
    }

    private ResultResponse toResultResponse(RagEvaluationResult value) {
        return new ResultResponse(
                value.getId(), value.getEvaluationCase().getId(), value.getCaseName(), value.getQuestion(),
                value.getExpectedAnswer(), value.getGeneratedAnswer(), parseIds(value.getExpectedProductIds()),
                parseIds(value.getRetrievedProductIds()), value.getRecallAtK(), value.getReciprocalRank(),
                value.getCitationPrecision(), value.getCitationCoverage(), value.getFaithfulness(),
                value.getAnswerRelevance(), value.getCompleteness(), value.getOverallScore(), value.isPassed(),
                value.isGrounded(), value.isExpectedGrounded(), value.isGroundednessMatch(),
                value.getLatencyMilliseconds(), value.getJudgeExplanation(), value.getError());
    }

    private CaseSnapshot snapshot(RagEvaluationCase value) {
        return new CaseSnapshot(
                value.getId(), value.getName(), value.getQuestion(), value.getExpectedAnswer(),
                Set.copyOf(value.getExpectedProductIds()), value.isExpectedGrounded());
    }

    private String configurationSnapshot() {
        return "chatModel=" + properties.getChatModel()
                + "; embeddingModel=" + properties.getEmbeddingModel()
                + "; topK=" + properties.getTopK()
                + "; maxContextChunks=" + properties.getMaxContextChunks()
                + "; minimumScore=" + properties.getMinimumScore();
    }

    private String joinIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) return "";
        return ids.stream().map(String::valueOf).collect(java.util.stream.Collectors.joining(","));
    }

    private List<Long> parseIds(String value) {
        if (value == null || value.isBlank()) return List.of();
        List<Long> result = new ArrayList<>();
        for (String part : value.split(",")) {
            try {
                result.add(Long.valueOf(part.trim()));
            } catch (NumberFormatException ignored) {
                // Ignore corrupt historic values while still returning the rest of the run.
            }
        }
        return result;
    }

    private String safeMessage(RuntimeException ex) {
        return ex.getMessage() == null || ex.getMessage().isBlank()
                ? ex.getClass().getSimpleName()
                : ex.getMessage();
    }

    private record CaseSnapshot(
            Long id,
            String name,
            String question,
            String expectedAnswer,
            Set<Long> expectedProductIds,
            boolean expectedGrounded) {
    }
}
