ALTER TABLE learner.learner_profile
    ADD COLUMN personality_id text NOT NULL DEFAULT 'FRIENDLY_MENTOR'
        CHECK (personality_id IN (
            'FRIENDLY_MENTOR', 'SARCASTIC_FRIEND', 'SENIOR_DEVELOPER', 'STRICT_TEACHER',
            'HR_RECRUITER', 'TECHNICAL_LEAD', 'CHILL_BUDDY', 'IELTS_EXAMINER'
        )),
    ADD COLUMN roast_level smallint NOT NULL DEFAULT 1 CHECK (roast_level BETWEEN 0 AND 3);
