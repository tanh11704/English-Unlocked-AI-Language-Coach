ALTER TABLE learner.learner_profile
    ADD COLUMN desired_retention numeric(3, 2) NOT NULL DEFAULT 0.90
    CHECK (desired_retention BETWEEN 0.80 AND 0.97);
