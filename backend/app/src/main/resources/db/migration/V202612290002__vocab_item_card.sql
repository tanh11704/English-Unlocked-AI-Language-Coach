ALTER TABLE vocab.deck ADD UNIQUE (id, user_id);

CREATE TABLE vocab.vocabulary_item (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    deck_id uuid NOT NULL,
    kind text NOT NULL CHECK (kind IN (
        'WORD', 'PHRASE', 'COLLOCATION', 'PHRASAL_VERB', 'IDIOM', 'PATTERN', 'PHONEME', 'CONNECTED_SPEECH'
    )),
    lemma text NOT NULL CHECK (lemma ~ '[^[:space:]]'),
    sense_key text NOT NULL DEFAULT 'default',
    ipa text,
    meaning_vi text,
    definition_en text,
    examples jsonb NOT NULL DEFAULT '[]',
    collocations text[] NOT NULL DEFAULT '{}',
    common_mistake jsonb,
    memory_hook text,
    origin text NOT NULL DEFAULT 'MANUAL',
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    UNIQUE (id, user_id),
    FOREIGN KEY (deck_id, user_id) REFERENCES vocab.deck (id, user_id)
);

CREATE UNIQUE INDEX vocabulary_item_active_key
    ON vocab.vocabulary_item (user_id, lemma, sense_key, kind) WHERE deleted_at IS NULL;
CREATE INDEX vocabulary_item_deck ON vocab.vocabulary_item (deck_id, user_id);

CREATE TABLE vocab.card (
    id uuid PRIMARY KEY,
    user_id uuid NOT NULL,
    item_id uuid NOT NULL,
    card_type text NOT NULL CHECK (card_type IN ('MEANING', 'CLOZE', 'LISTENING', 'SPEAKING')),
    front jsonb NOT NULL,
    back jsonb NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now(),
    updated_at timestamptz NOT NULL DEFAULT now(),
    deleted_at timestamptz,
    FOREIGN KEY (item_id, user_id) REFERENCES vocab.vocabulary_item (id, user_id),
    UNIQUE (item_id, card_type)
);
