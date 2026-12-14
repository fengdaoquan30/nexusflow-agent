CREATE EXTENSION IF NOT EXISTS vector;

CREATE TABLE IF NOT EXISTS model_provider_configs (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(100) NOT NULL UNIQUE,
    provider        VARCHAR(50)  NOT NULL,
    base_url        VARCHAR(255) NOT NULL,
    api_key         VARCHAR(255) DEFAULT '',
    chat_model      VARCHAR(120) NOT NULL,
    embedding_model VARCHAR(120) DEFAULT '',
    temperature     DOUBLE PRECISION DEFAULT 0.3,
    max_tokens      INTEGER DEFAULT 2048,
    is_default      BOOLEAN DEFAULT FALSE,
    demo_mode       BOOLEAN DEFAULT FALSE,
    enabled         BOOLEAN DEFAULT TRUE,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS chat_sessions (
    id              BIGSERIAL PRIMARY KEY,
    title           VARCHAR(200) NOT NULL,
    model_config_id BIGINT REFERENCES model_provider_configs(id) ON DELETE SET NULL,
    system_prompt   TEXT,
    created_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS agent_executions (
    id                BIGSERIAL PRIMARY KEY,
    session_id        BIGINT NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    user_query        TEXT NOT NULL,
    state             VARCHAR(32) NOT NULL,
    plan_json         TEXT,
    model_name        VARCHAR(120),
    iteration_count   INTEGER DEFAULT 0,
    total_duration_ms BIGINT DEFAULT 0,
    error_message     TEXT,
    created_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_agent_executions_session_id ON agent_executions(session_id);

CREATE TABLE IF NOT EXISTS agent_steps (
    id             BIGSERIAL PRIMARY KEY,
    execution_id   BIGINT NOT NULL REFERENCES agent_executions(id) ON DELETE CASCADE,
    step_index     INTEGER NOT NULL,
    step_type      VARCHAR(32) NOT NULL,
    state          VARCHAR(32) NOT NULL,
    title          VARCHAR(255) NOT NULL,
    tool_name      VARCHAR(100),
    input_payload  TEXT,
    output_payload TEXT,
    duration_ms    BIGINT DEFAULT 0,
    created_at     TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_agent_steps_execution_id ON agent_steps(execution_id);

CREATE TABLE IF NOT EXISTS chat_messages (
    id            BIGSERIAL PRIMARY KEY,
    session_id    BIGINT NOT NULL REFERENCES chat_sessions(id) ON DELETE CASCADE,
    role          VARCHAR(20) NOT NULL,
    content       TEXT NOT NULL,
    execution_id  BIGINT REFERENCES agent_executions(id) ON DELETE SET NULL,
    metadata_json TEXT,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_chat_messages_session_id ON chat_messages(session_id);

CREATE TABLE IF NOT EXISTS knowledge_documents (
    id          BIGSERIAL PRIMARY KEY,
    filename    VARCHAR(255) NOT NULL,
    file_type   VARCHAR(32)  NOT NULL,
    file_size   BIGINT NOT NULL DEFAULT 0,
    chunk_count INTEGER NOT NULL DEFAULT 0,
    status      VARCHAR(32) NOT NULL DEFAULT 'INDEXED',
    summary     TEXT,
    created_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at  TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE IF NOT EXISTS knowledge_chunks (
    id            BIGSERIAL PRIMARY KEY,
    document_id   BIGINT NOT NULL REFERENCES knowledge_documents(id) ON DELETE CASCADE,
    chunk_index   INTEGER NOT NULL,
    content       TEXT NOT NULL,
    token_count   INTEGER NOT NULL DEFAULT 0,
    metadata_json TEXT,
    embedding     vector(1536) NOT NULL,
    created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_knowledge_chunks_document_id ON knowledge_chunks(document_id);
CREATE INDEX IF NOT EXISTS idx_knowledge_chunks_embedding_hnsw
    ON knowledge_chunks USING hnsw (embedding vector_cosine_ops);
