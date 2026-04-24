# Hydro Knowledge Agent (Java)

Java multi-module starter for a hydro knowledge base agent platform.
Current specialty plugin: `basin-planning`.
Now includes a working Spring AI + PostgreSQL/pgvector RAG pipeline.

## Modules

- `hydro-plugin-spi`: Specialty plugin extension contracts
- `hydro-agent-core`: Plugin registry and agent orchestration skeleton
- `hydro-plugin-basin-planning`: Basin-planning plugin implementation
- `hydro-api`: Spring Boot API entrypoint
- `data_contracts/sql`: PostgreSQL + pgvector + PostGIS DDL

## Quick Start

```bash
# Windows PowerShell
$env:JAVA_HOME="C:\Program Files\Java\jdk-21"
$env:Path="$env:JAVA_HOME\bin;$env:Path"

# Set DashScope key (OPENAI_API_KEY is still accepted as fallback)
$env:AI_DASHSCOPE_API_KEY="sk-xxxx"

# Build
mvn -q -DskipTests package

# Run API
mvn -q -pl hydro-api spring-boot:run
```

## Run Without Docker

Use a native/local PostgreSQL instance (Windows service or remote managed DB), then run Spring only.

1. Ensure PostgreSQL is reachable, e.g. `localhost:5432`.
2. Create DB/user as needed, then enable extension:
   `CREATE EXTENSION IF NOT EXISTS vector;`
3. Configure env vars in PowerShell:

```bash
$env:PG_URL="jdbc:postgresql://localhost:5432/hydro"
$env:PG_USER="hydro"
$env:PG_PASSWORD="hydro"
$env:AI_DASHSCOPE_API_KEY="sk-xxxx"
$env:DASHSCOPE_BASE_URL="https://dashscope.aliyuncs.com"
$env:DASHSCOPE_CHAT_MODEL="qwen-plus"
$env:DASHSCOPE_EMBED_MODEL="text-embedding-v3"
```

4. Start app:

```bash
mvn -q -pl hydro-api spring-boot:run
```

If your PostgreSQL is remote, just point `PG_URL/PG_USER/PG_PASSWORD` to that server.

Planning endpoint:

```bash
curl -X POST http://localhost:8080/api/v1/planning/run \
  -H "Content-Type: application/json" \
  -d '{
    "specialty": "basin-planning",
    "taskType": "SCHEME_COMPARISON",
    "watershedCode": "YRB",
    "planningYear": "2035",
    "prompt": "对比方案A和方案B的供需平衡和生态约束"
  }'
```

RAG ingest endpoint:

```bash
curl -X POST http://localhost:8080/api/v1/rag/ingest \
  -H "Content-Type: application/json" \
  -d '{
    "documents": [
      {
        "docId": "BP-001",
        "title": "某流域规划报告",
        "source": "规划报告",
        "specialty": "basin-planning",
        "pageNo": 12,
        "clauseAnchor": "3.2.1",
        "content": "2035年规划目标包含生态流量保障与供需平衡约束。"
      }
    ]
  }'
```

If `pageNo` / `clauseAnchor` is not provided, the system will auto-parse candidate anchors
from title/content (for example `第12页`, `P12`, `前言`, `第一章`, `一、`, `（一）`, `1、`, `第八条`, `3.2.1`).
Anchors are resolved at chunk-level (different chunks can have different clause anchors).

RAG file ingest endpoint (`pdf/doc/docx`, async task):

```bash
# 1) submit file
curl -X POST "http://localhost:8080/api/v1/rag/ingest/file" \
  -F "file=@D:/docs/basin-plan.pdf" \
  -F "specialty=basin-planning" \
  -F "source=规划报告" \
  -F "docId=BP-FILE-001" \
  -F "title=某流域规划报告"

# response example:
# {"taskId":"...","status":"PENDING","message":"文件已接收，正在异步解析并入库。"}

# 2) query task status
curl "http://localhost:8080/api/v1/rag/ingest/file/tasks/{taskId}"
```

Notes:

- current parser is Apache Tika (supports `pdf/doc/docx`)
- scanned-image PDF is not OCRed in this phase (text PDF works best)
- max upload size can be tuned by `hydro.rag.file-ingest.max-file-size-bytes` (default 20MB)

RAG ask endpoint:

```bash
curl -X POST http://localhost:8080/api/v1/rag/ask \
  -H "Content-Type: application/json" \
  -d '{
    "specialty": "basin-planning",
    "question": "2035年规划的核心约束是什么？",
    "topK": 4
  }'
```

RAG ask stream endpoint (same path, SSE mode):

```bash
curl -N -X POST "http://localhost:8080/api/v1/rag/ask?stream=true" \
  -H "Content-Type: application/json" \
  -H "Accept: text/event-stream" \
  -d '{
    "specialty": "basin-planning",
    "question": "2035年规划的核心约束是什么？",
    "topK": 4
  }'
```

SSE events:

- `delta`: incremental token chunks
- `done`: final payload (`answer`, `sources`)
- `error`: error message

Offline eval endpoint (Recall@K + Citation Accuracy):

```bash
curl -X POST http://localhost:8080/api/v1/rag/eval/offline \
  -H "Content-Type: application/json" \
  --data-binary @data_contracts/eval/rag_eval_set.sample.json
```

Ask visual tester page:

```bash
http://localhost:8080/rag-ask-tester.html
```

## RAG ETL Chunking (Now Enabled)

`/api/v1/rag/ingest` now runs a lightweight ETL chunking pipeline before writing to pgvector:

- normalize line breaks and extra blank lines
- split long text into overlap chunks
- store chunk metadata (`chunkId`, `chunkIndex`, `chunkCount`, `startOffset`, `endOffset`)

Tune chunking by env vars (optional):

```bash
$env:RAG_CHUNK_SIZE="900"
$env:RAG_CHUNK_OVERLAP="160"
$env:RAG_CHUNK_MIN_LENGTH="240"
$env:RAG_EMBED_BATCH_SIZE="10"
$env:PGVECTOR_DIMENSIONS="1024"
$env:RAG_QUERY_REWRITE_ENABLED="true"
$env:RAG_QUERY_REWRITE_MIN_LENGTH="22"
$env:RAG_QUERY_REWRITE_MAX_OUTPUT_LENGTH="80"
```

If your existing `public.vector_store` was created with another dimension, run:

```sql
\i data_contracts/sql/003_align_vector_store_dim.sql
```

## Hybrid Retrieval & Citation (Now Enabled)

Current `/api/v1/rag/ask` pipeline now includes:

1. hybrid retrieval: vector similarity + PostgreSQL full-text retrieval fusion
2. specialty routing: retrieval filtered by `specialty` and preferred source types
3. citation validator: strictly verify model citation indexes are within hit range, retry once on failure
4. citation post-processing: auto-append exact anchors (`docId/chunkId/page/clause/offset`)

## Query Rewrite (Now Enabled)

Before retrieval, long or ambiguous questions can be rewritten into concise retrieval queries:

1. trigger by heuristics (`length/newline/ambiguous markers`)
2. rewrite via LLM with specialty context
3. fallback to original question if rewritten query yields no hits

This is applied in both:

- `/api/v1/rag/ask`
- `/api/v1/rag/eval/offline`

## Offline Evaluation (Now Enabled)

`/api/v1/rag/eval/offline` supports batch evaluation with:

1. `Recall@K`: expected doc ids hit ratio in topK retrieval results
2. `Citation Accuracy`: matched citation anchors / returned anchors (precision-style)

Sample dataset:

- `data_contracts/eval/rag_eval_set.sample.json`

## Next Build Steps

1. Add OCR fallback for scanned PDF and image-based docs
2. Add threshold gates for auto-regression (fail pipeline when metrics drop)
3. Add eval report export (JSON + markdown summary)
