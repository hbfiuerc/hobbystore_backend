# Backend setup

The backend no longer stores credentials in source control. Configure the
variables listed in `.env.example` in your IDE, terminal, container, or hosting
platform before starting the application. For local development, copy the
template to a gitignored `.env` file in the backend directory; Spring imports it
automatically.

At minimum, local startup requires:

- `DB_PASSWORD`
- `JWT_SECRET` for stable login sessions.

Create the local file once, fill in its values, and then run Maven normally:

```powershell
Copy-Item .env.example .env
mvn spring-boot:run
```

`.env` is imported automatically by Spring and is ignored by Git. Do not paste
real credentials into `.env.example`, source files, screenshots, chat messages,
or commits.

Features also require their corresponding credentials: mail, Cloudinary,
Gemini, Google OAuth, and VNPay.

## VNPay

Register a sandbox merchant at <https://sandbox.vnpayment.vn/devreg>. VNPay
sends the sandbox `TMN Code` and `Hash Secret` to the registered email. Put
those values in `VNPAY_TMN_CODE` and `VNPAY_HASH_SECRET`; never reuse values
that have appeared in source control.

Keep `VNPAY_RETURN_URL=http://localhost:5173/payment-result` for local browser
testing. In the VNPay merchant configuration, set the public IPN URL to
`https://<stable-backend-host>/api/payment/vnpay-ipn`. The browser return URL
only displays the result; the server-to-server IPN is the source of truth.

The IPN host must be stable and publicly reachable over HTTPS. Use either the
deployed backend URL or a Cloudflare Named Tunnel attached to a domain you own.
Do not use a Quick Tunnel URL for persistent VNPay configuration because that
URL changes when the tunnel restarts. See `PAYMENT_FLOW.md` for the state
transitions and sandbox testing notes.

## RAG chatbot

Đọc [RAG_GUIDE_VI.md](RAG_GUIDE_VI.md) để hiểu từ kiến thức nền, cơ chế
embedding/retrieval/generation đến cách từng package backend và frontend hoạt
động. Các metric và API đánh giá được tóm tắt riêng trong
[RAG_EVALUATION.md](RAG_EVALUATION.md).

The RAG chatbot uses MySQL as the source of truth, Gemini for embeddings and
answer generation, and Qdrant as its vector index. Start Qdrant locally with:

```powershell
docker compose -f docker-compose.rag.yml up -d
```

Create a Gemini API key from Google AI Studio at
<https://aistudio.google.com/app/apikey>. Set `GEMINI_API_KEY` and
`RAG_ENABLED=true`, then restart the backend. If a key has ever appeared in a
chat message, terminal log, screenshot, or commit, revoke it and create a new
one before use.

Sign in as an administrator and start a background full re-index:

```text
POST /api/admin/rag/reindex
GET  /api/admin/rag/status
```

The same actions are available in the admin UI under **Tri thức chatbot**.
Set `RAG_REINDEX_CRON` to a Spring cron expression (for example,
`0 0 3 * * ?` for 03:00 every day) if scheduled full re-indexing is needed.
The default value `-` disables the schedule to avoid unnecessary embedding cost.

The chatbot endpoint remains `POST /api/chat`. Product price, stock and status
are always loaded from MySQL after retrieval; Qdrant is only the search index.

Quality evaluation is available under **Tri thức chatbot > Đánh giá chất
lượng**. Create a ground-truth dataset, then run the asynchronous evaluation to
measure retrieval, citations, faithfulness, relevance, and completeness. See
`RAG_EVALUATION.md` for metric definitions and API details. The run size and
pass threshold can be configured with `RAG_EVALUATION_MAX_CASES` and
`RAG_EVALUATION_PASS_THRESHOLD`.

`JWT_SECRET` must be Base64 encoded and contain at least 32 random bytes. One
way to generate it in PowerShell is:

```powershell
$bytes = New-Object byte[] 48
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($bytes)
[Convert]::ToBase64String($bytes)
```

Run checks from the `hobbystore` directory:

```powershell
mvn test
```

Tests use an isolated in-memory H2 database through the `test` profile. They do
not connect to the local MySQL database.

All credentials that were previously committed must be rotated at the provider
(Gmail, Cloudinary, Gemini, and VNPay). Removing them from the current file does
not invalidate copies in Git history.
