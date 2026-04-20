-- Optional bootstrap script for environments that manage schema manually.
-- Spring AI can auto-create vector_store when
-- spring.ai.vectorstore.pgvector.initialize-schema=true.

CREATE EXTENSION IF NOT EXISTS vector;
