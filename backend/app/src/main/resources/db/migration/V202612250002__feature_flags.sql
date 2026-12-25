INSERT INTO infra.feature_flag (key, value)
VALUES ('flex_talk.voice', 'false'),
       ('shadowing.audio_upload', 'false'),
       ('pron.provider', '"none"'),
       ('realtime.enabled', 'false')
ON CONFLICT (key) DO NOTHING;
