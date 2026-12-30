CREATE SCHEMA vocab;

CREATE TABLE vocab.deck (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    name text NOT NULL CHECK (name ~ '[^[:space:]]'),
    description text,
    source text NOT NULL DEFAULT 'USER',
    topic_context_id uuid,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz
);

CREATE INDEX deck_active_owner ON vocab.deck (user_id, created_at, id) WHERE deleted_at IS NULL;
