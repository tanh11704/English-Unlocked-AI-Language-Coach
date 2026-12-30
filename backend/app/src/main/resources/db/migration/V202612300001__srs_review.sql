ALTER TABLE srs.card_state ADD COLUMN learning_step integer;
ALTER TABLE srs.card_state ADD CONSTRAINT valid_learning_step CHECK (
    CASE state
        -- EUALC-31 allowed LEARNING without a recorded review or step.
        WHEN 'LEARNING' THEN COALESCE(learning_step IN (0, 1), last_review IS NULL)
        WHEN 'RELEARNING' THEN learning_step IS NOT NULL AND learning_step = 0
        ELSE learning_step IS NULL
    END
);

CREATE TABLE srs.review_log (
    client_review_id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    card_id uuid NOT NULL REFERENCES srs.card_state(card_id),
    rating smallint NOT NULL CHECK (rating BETWEEN 1 AND 4),
    state_before text NOT NULL CHECK (state_before IN ('NEW','LEARNING','REVIEW','RELEARNING')),
    reviewed_at timestamptz NOT NULL,
    state_after text NOT NULL CHECK (state_after IN ('LEARNING','REVIEW','RELEARNING')),
    due timestamptz NOT NULL CHECK (due > reviewed_at),
    difficulty double precision NOT NULL CHECK (difficulty BETWEEN 1 AND 10),
    stability double precision NOT NULL CHECK (stability > 0),
    retrievability_before double precision NOT NULL CHECK (retrievability_before BETWEEN 0 AND 1)
);
CREATE INDEX review_log_by_card ON srs.review_log (user_id, card_id, reviewed_at);
