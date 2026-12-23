# RAG quality evaluation

The RAG module includes an evaluation pipeline so retrieval and answer quality
can be compared after changes to prompts, chunking, embeddings, reranking, or
the knowledge base.

## Evaluation dataset

Administrators manage test cases at **Admin > Tri thức chatbot > Đánh giá chất
lượng**. Each enabled test case contains:

- a stable name and optional tags;
- a representative customer question;
- a reference answer containing the facts that a good answer should cover;
- one or more expected product IDs used as retrieval ground truth.
- whether the chatbot is expected to find grounded context or safely abstain.

Evaluation results store question and answer snapshots. Editing a test case does
not rewrite historic runs.

## Metrics

- **Recall@K**: fraction of expected products present in the retrieved sources.
- **MRR**: reciprocal rank of the first expected product. A correct result at
  rank 1 scores `1.0`, at rank 2 scores `0.5`.
- **Citation precision**: fraction of `[SP-id]` citations that refer to a source
  actually retrieved for that answer.
- **Citation coverage**: fraction of expected products cited in the answer.
- **Faithfulness**: whether answer claims are supported by retrieved context.
- **Answer relevance**: whether the answer directly addresses the question.
- **Completeness**: coverage of the reference answer's important facts.

Retrieval and citation metrics are deterministic. Faithfulness, relevance, and
completeness use Gemini structured JSON output as an LLM judge. If the judge is
unavailable, the deterministic metrics are still saved, but the case cannot
pass because the quality assessment is incomplete.

For an unanswerable test, turn off **kỳ vọng RAG tìm được ngữ cảnh** and provide
the expected refusal as the reference answer. The groundedness match then passes
only when the chatbot correctly abstains instead of inventing an answer.

The overall score is the mean of all available metrics. A case passes only when
it is grounded, the LLM judge completed, and the score meets
`RAG_EVALUATION_PASS_THRESHOLD` (default `0.70`).

## API

All endpoints require `ROLE_ADMIN`:

```text
GET  /api/admin/rag/evaluation/cases
POST /api/admin/rag/evaluation/cases
PUT  /api/admin/rag/evaluation/cases/{id}

POST /api/admin/rag/evaluation/runs
GET  /api/admin/rag/evaluation/runs?limit=10
GET  /api/admin/rag/evaluation/runs/latest
GET  /api/admin/rag/evaluation/runs/{id}
```

Runs execute asynchronously and persist progress after every test case. The
configuration snapshot records the chat model, embedding model, `topK`, context
limit, and minimum retrieval score used by the run.

## Recommended dataset

Start with 20-30 questions covering exact SKU queries, product comparison,
stock and price, vague Vietnamese queries, unavailable products, spelling
mistakes, and questions that must be refused because the knowledge base does
not contain enough evidence. Add a regression case whenever a real chatbot
failure is discovered.
