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

# Set OpenAI key
$env:OPENAI_API_KEY="sk-xxxx"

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
$env:OPENAI_API_KEY="sk-xxxx"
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
        "content": "2035年规划目标包含生态流量保障与供需平衡约束。"
      }
    ]
  }'
```

RAG ask endpoint:

```bash
curl -X POST http://localhost:8080/api/v1/rag/ask \
  -H "Content-Type: application/json" \
  -d '{
    "question": "2035年规划的核心约束是什么？",
    "topK": 4
  }'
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
$env:PGVECTOR_DIMENSIONS="1024"
```

If your existing `public.vector_store` was created with another dimension, run:

```sql
\i data_contracts/sql/003_align_vector_store_dim.sql
```

## Next Build Steps

1. Add citation post-processing to enforce exact clause/page anchors
2. Add hybrid retrieval (BM25 + vector) for better recall on regulation terms
3. Add multi-plugin routing so each specialty uses its own retrieval filter
