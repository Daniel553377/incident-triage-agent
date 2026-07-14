# Incident Triage Agent

An internal tool for on-call engineers. Given a free-text **production-incident
description**, it produces a structured, machine-readable verdict: a **category**,
a short **summary** (what's happening, who's affected, how critical), a **severity**
(`low` / `medium` / `high`), and up to **3 root-cause hypotheses**, each with 2–3
concrete diagnostic **next steps**.

The LLM is used as a controlled component, not a single black-box call: the
orchestrator CLI parses the incident, retrieves relevant context (service catalog +
past incidents), asks Claude for a JSON verdict through a separate `llm-agent`
service, validates it, and **re-prompts on bad output** — so the result is always a
well-formed JSON object.

---

## Prerequisites (local machine)

For the one-click path you only need:

- **Docker Desktop** with **Docker Compose v2** (`docker compose version` ≥ 2.20 — `--wait` is used).
- An **Anthropic API key** — your own, from <https://console.anthropic.com/> → *API keys*
  (add credits under *Billing*). Requests and billing go through **your** Anthropic account.

> The Java build happens **inside** Docker (multi-stage), so a local JDK/Maven is **not**
> required to run the app — only **JDK 17 + Maven 3.9** if you want to run the automated
> tests locally.

---

## Secure API key handling

The key is your own credential and is handled carefully:

- **Never committed, never baked into an image.** `.env` and `secrets/` are git-ignored;
  the repo ships only `.env.example`.
- **Only `llm-agent` receives it** — the orchestrator never sees the key.
- **Preferred:** a file-based Docker secret at `/run/secrets/anthropic_api_key`
  (read via `ANTHROPIC_API_KEY_FILE`), which does not leak through `docker inspect` /
  process listings the way an env var can. Resolution order (never logged):
  `ANTHROPIC_API_KEY_FILE` → `ANTHROPIC_API_KEY` → **fail fast**.

Provide your key in either of these (the deploy script also prompts for it, hidden, if missing):

```bash
# Preferred — a file secret (git-ignored):
echo "sk-ant-...yourkey..." > secrets/anthropic_api_key.txt

# OR — the .env fallback:
cp .env.example .env       # then set ANTHROPIC_API_KEY=sk-ant-...
```

---

## Run — one click

```powershell
.\deploy.ps1     # Windows (PowerShell)
```

```bash
./deploy.sh      # Linux / macOS / Git-Bash
```

The script checks Docker → ensures the key (prompts hidden if missing) → builds both
images → starts `llm-agent` and **waits until it is healthy** → runs the orchestrator
against `samples/inc-101.txt` and prints the JSON verdict.

### Example output

```json
{
  "category": "External payment provider issue",
  "summary": "The external provider PayGate is timing out, causing mass card-payment failures; customer-facing and high impact.",
  "severity": "high",
  "hypotheses": [
    {
      "title": "Degradation or incident on the PayGate side",
      "reasoning": "Timeouts appear only when calling PayGate while other services remain stable.",
      "next_steps": [
        "Check the PayGate status page and recent provider notifications",
        "Compare error/latency metrics for PayGate vs. other payment providers",
        "If possible, shift part of the traffic to an alternative provider"
      ]
    }
  ]
}
```

### Output contract & recovery

Every run returns this shape:

```jsonc
{
  "category": "string (one of the taxonomy labels)",
  "summary":  "string",
  "severity": "low | medium | high",
  "hypotheses": [
    { "title": "string", "reasoning": "string", "next_steps": ["string", "string"] }
  ]
}
```

Taxonomy: `External payment provider issue`, `DB degradation caused by reporting`,
`Notification delivery issue`, `User authentication errors`, `Other`.

If the model returns invalid JSON, the wrong shape, or a non-English response, the
orchestrator re-prompts Claude with the specific validation errors appended, up to
`TRIAGE_MAX_RETRIES` times. If every attempt still fails, it returns a degraded-but-valid
verdict (`category: "Other"`, `severity: "medium"`, with an explanatory note) so the
output is always well-formed.

---

## Configuration

All settings are external (env vars; see `.env.example`). Defaults in parentheses.

| Variable | Service | Purpose |
|---|---|---|
| `ANTHROPIC_API_KEY_FILE` | llm-agent | Path to the mounted key secret (preferred). |
| `ANTHROPIC_API_KEY` | llm-agent | Key as an env var (fallback). |
| `TRIAGE_MODEL` | llm-agent | Claude model (`claude-opus-4-8`). |
| `TRIAGE_EFFORT` | llm-agent | Reasoning effort: low/medium/high/max (`medium`). |
| `TRIAGE_STRICT_SCHEMA` | llm-agent | Also enforce the API structured-output schema (`false`). |
| `LLM_AGENT_URL` | orchestrator | llm-agent base URL (`http://llm-agent:8080`). |
| `TRIAGE_MAX_RETRIES` | orchestrator | Re-prompts on invalid/failed output (`2`). |
| `TRIAGE_TIMEOUT_SECONDS` | orchestrator | Per-request timeout to llm-agent (`60`). |

> A couple of test requests cost only cents. To use a cheaper model set, e.g.,
> `TRIAGE_MODEL=claude-sonnet-4-6` in `.env`.

---

## Example requests

Once the stack is running, send incidents to the CLI with `run`. Sample incident files
are mounted into the container at `/app/samples/`.

**By file:**

```powershell
.\run.ps1 --file /app/samples/inc-102.txt
```
```bash
./run.sh --file /app/samples/inc-103.txt
```

**By inline text:**

```powershell
.\run.ps1 --text "auth-service returns 401 with invalid token signatures; other services look fine"
```
```bash
./run.sh --text "notification-service has intermittent SMTP connection errors; top-up emails are not delivered"
```

**By stdin:**

```bash
echo "reporting-service long analytical queries spike DB CPU; /payments/create returns 504" | ./run.sh -
```

### Sample incidents & expected verdicts

| File | Incident (short) | Expected category | Severity |
|---|---|---|---|
| `inc-101.txt` | card payments fail; PayGate timeouts from 12:05 UTC | External payment provider issue | high |
| `inc-102.txt` | `/payments/create` slow; reporting-service long queries; 504s | DB degradation caused by reporting | high |
| `inc-103.txt` | top-up emails missing; SMTP errors; balances correct | Notification delivery issue | medium |
| `inc-104.txt` | 401s on mobile login; invalid token signatures | User authentication errors | medium / high |
| `inc-105-edge.txt` | mixed signals during the nightly reporting window | ambiguous — a reasoned pick | medium |

> Outputs are model-generated, so wording varies run to run; the category/severity should
> land as above. `inc-105-edge.txt` is deliberately ambiguous to show grounded reasoning.

**Automated tests** (offline — no key or network; the Anthropic API and llm-agent are
mocked with WireMock, and coverage is gated at ≥ 80% per module):

```bash
mvn clean verify
```

---

## Trade-offs

**Simplified to fit the time box:**

- Retrieval is keyword-overlap ("RAG-lite"), not embeddings — fine for a tiny, fixed knowledge base.
- Language detection is a lightweight non-Latin-ratio heuristic, not a full language model.
- The orchestrator is a one-shot CLI (no HTTP front); one model call per attempt; no persistence/metrics/tracing.

**With more time:**

- Embedding-based retrieval and a larger, curated incident corpus.
- A labelled eval harness measuring category/severity accuracy and recovery rate.
- Confidence scores, request tracing/observability, and structured logging.
- An HTTP API (or queue) in front of the orchestrator; a managed secrets store; per-tenant key isolation.
