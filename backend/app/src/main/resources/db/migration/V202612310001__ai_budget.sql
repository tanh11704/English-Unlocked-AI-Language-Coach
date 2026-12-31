CREATE TABLE ai.budget (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    scope text NOT NULL,
    scope_ref text,
    period text NOT NULL CHECK (period IN ('DAILY', 'MONTHLY')),
    limit_usd numeric(10,2) NOT NULL CHECK (limit_usd >= 0),
    warn_pct smallint NOT NULL DEFAULT 80 CHECK (warn_pct BETWEEN 0 AND 100),
    CHECK ((scope = 'GLOBAL' AND scope_ref IS NULL) OR
           (scope = 'USER' AND scope_ref IS NOT NULL AND scope_ref = (scope_ref::uuid)::text)),
    UNIQUE NULLS NOT DISTINCT (scope, scope_ref, period)
);

CREATE INDEX idx_usage_created_at ON ai.ai_usage_log (created_at);

CREATE TABLE ai.budget_audit (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    budget_id uuid NOT NULL,
    task text NOT NULL,
    from_model text NOT NULL,
    to_model text NOT NULL,
    reason text NOT NULL,
    spent_usd numeric(20,6) NOT NULL,
    limit_usd numeric(10,2) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
