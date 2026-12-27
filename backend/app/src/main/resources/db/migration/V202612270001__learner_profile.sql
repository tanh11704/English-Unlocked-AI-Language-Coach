CREATE SCHEMA learner;

CREATE TABLE learner.learner_profile (
    user_id uuid PRIMARY KEY,
    daily_minutes integer NOT NULL DEFAULT 30 CHECK (daily_minutes BETWEEN 5 AND 240),
    profession text,
    tech_stack text[],
    source_language text NOT NULL DEFAULT 'vi',
    target_language text NOT NULL DEFAULT 'en',
    target_locale text NOT NULL DEFAULT 'en-US',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now()
);

CREATE TABLE learner.learning_goal (
    user_id uuid NOT NULL REFERENCES learner.learner_profile(user_id) ON DELETE CASCADE,
    goal text NOT NULL CHECK (btrim(goal) <> ''),
    PRIMARY KEY (user_id, goal)
);
