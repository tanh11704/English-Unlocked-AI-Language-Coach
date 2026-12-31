CREATE TABLE learner.learner_interest (
    user_id uuid NOT NULL,
    tag text NOT NULL,
    custom_text text,
    PRIMARY KEY (user_id, tag),
    CHECK ((tag = 'custom') = (custom_text IS NOT NULL))
);
