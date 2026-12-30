CREATE SCHEMA srs;

CREATE TABLE srs.card_state (
    card_id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    state text NOT NULL DEFAULT 'NEW' CHECK (state IN ('NEW', 'LEARNING', 'REVIEW', 'RELEARNING')),
    difficulty double precision,
    stability double precision,
    due timestamptz NOT NULL,
    last_review timestamptz,
    reps integer NOT NULL DEFAULT 0 CHECK (reps >= 0),
    lapses integer NOT NULL DEFAULT 0 CHECK (lapses >= 0),
    scheduler_version text NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE INDEX card_state_due ON srs.card_state (user_id, due) WHERE state <> 'NEW';
