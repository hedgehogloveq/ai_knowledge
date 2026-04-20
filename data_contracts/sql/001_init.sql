-- Enable required extensions
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS postgis;

CREATE TABLE IF NOT EXISTS kb_document (
    id BIGSERIAL PRIMARY KEY,
    doc_code VARCHAR(128) UNIQUE NOT NULL,
    title VARCHAR(512) NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    source_org VARCHAR(256),
    basin_code VARCHAR(64),
    region_code VARCHAR(64),
    effective_date DATE,
    expiry_date DATE,
    version_tag VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS kb_chunk (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES kb_document(id),
    chunk_no INT NOT NULL,
    content TEXT NOT NULL,
    tsv tsvector,
    embedding vector(1024),
    section_title VARCHAR(256),
    page_no INT,
    citation_anchor VARCHAR(256),
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    UNIQUE (document_id, chunk_no)
);

CREATE INDEX IF NOT EXISTS idx_kb_chunk_tsv ON kb_chunk USING GIN(tsv);
CREATE INDEX IF NOT EXISTS idx_kb_chunk_embedding ON kb_chunk USING ivfflat (embedding vector_cosine_ops);

CREATE TABLE IF NOT EXISTS rule_clause (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(64) UNIQUE NOT NULL,
    clause_text TEXT NOT NULL,
    source_doc_code VARCHAR(128),
    source_type VARCHAR(64),
    basin_code VARCHAR(64),
    effective_date DATE,
    expiry_date DATE,
    severity VARCHAR(16) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS planning_task (
    id BIGSERIAL PRIMARY KEY,
    task_code VARCHAR(128) UNIQUE NOT NULL,
    specialty VARCHAR(64) NOT NULL,
    task_type VARCHAR(64) NOT NULL,
    watershed_code VARCHAR(64) NOT NULL,
    planning_year VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    created_by VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS planning_run (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL REFERENCES planning_task(id),
    trace_id VARCHAR(128) NOT NULL,
    model_name VARCHAR(128),
    token_input INT,
    token_output INT,
    elapsed_ms INT,
    tools_called JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS planning_output (
    id BIGSERIAL PRIMARY KEY,
    run_id BIGINT NOT NULL REFERENCES planning_run(id),
    confidence_level VARCHAR(32) NOT NULL,
    result_json JSONB NOT NULL,
    citations JSONB NOT NULL,
    uncertainty_notes JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS geo_feature (
    id BIGSERIAL PRIMARY KEY,
    feature_type VARCHAR(64) NOT NULL,
    feature_code VARCHAR(128) UNIQUE NOT NULL,
    feature_name VARCHAR(256),
    basin_code VARCHAR(64),
    geom geometry(Geometry, 4326) NOT NULL,
    attrs JSONB,
    created_at TIMESTAMP NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_geo_feature_geom ON geo_feature USING GIST(geom);
