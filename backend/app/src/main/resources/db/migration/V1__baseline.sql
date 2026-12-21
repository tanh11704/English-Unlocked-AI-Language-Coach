CREATE EXTENSION IF NOT EXISTS citext;

CREATE SCHEMA identity;
CREATE SCHEMA infra;
CREATE SCHEMA ai;

CREATE TABLE identity.app_user (
    id uuid PRIMARY KEY,
    email citext UNIQUE NOT NULL,
    email_verified boolean NOT NULL DEFAULT false,
    display_name text,
    timezone text NOT NULL DEFAULT 'Asia/Ho_Chi_Minh',
    ui_locale text NOT NULL DEFAULT 'vi',
    status text NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'SUSPENDED', 'DELETED')),
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE TABLE infra.outbox_event (
    id uuid PRIMARY KEY,
    aggregate_type text NOT NULL,
    aggregate_id uuid NOT NULL,
    event_type text NOT NULL,
    payload jsonb NOT NULL,
    occurred_at timestamptz NOT NULL DEFAULT now(),
    published_at timestamptz,
    attempts int NOT NULL DEFAULT 0
);

CREATE TABLE infra.processed_event (
    event_id uuid NOT NULL,
    handler text NOT NULL,
    processed_at timestamptz NOT NULL DEFAULT now(),
    PRIMARY KEY (event_id, handler)
);

CREATE TABLE infra.feature_flag (
    key text PRIMARY KEY,
    value jsonb NOT NULL,
    description text,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE ai.ai_model_config (
    task text PRIMARY KEY,
    provider text NOT NULL,
    model text NOT NULL,
    params jsonb NOT NULL,
    fallback_task text,
    degrade_to text,
    max_input_tokens int,
    max_output_tokens int,
    enabled boolean NOT NULL DEFAULT true
);

CREATE TABLE ai.ai_usage_log (
    id uuid PRIMARY KEY,
    user_id uuid,
    task text NOT NULL,
    provider text NOT NULL,
    model text NOT NULL,
    prompt_version text,
    input_tokens int,
    output_tokens int,
    audio_seconds numeric(8,2),
    cost_usd numeric(10,6) NOT NULL,
    latency_ms int,
    status text NOT NULL,
    trace_id text,
    created_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX idx_usage_user_day ON ai.ai_usage_log(user_id, created_at);
