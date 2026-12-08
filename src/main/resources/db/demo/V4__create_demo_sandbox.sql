CREATE SCHEMA cityfix_demo;

CREATE TABLE cityfix_demo.admission (
    singleton boolean PRIMARY KEY CHECK (singleton)
);
INSERT INTO cityfix_demo.admission VALUES (true);

CREATE TABLE cityfix_demo.sessions (
    id uuid PRIMARY KEY,
    created_at timestamptz NOT NULL,
    expires_at timestamptz NOT NULL CHECK (expires_at > created_at),
    closed_at timestamptz,
    perspective text NOT NULL CHECK (perspective IN ('CIUDADANO', 'OPERADOR', 'ADMIN')),
    generation uuid NOT NULL,
    claims_created integer NOT NULL DEFAULT 0 CHECK (claims_created >= 0),
    mutations integer NOT NULL DEFAULT 0 CHECK (mutations >= 0),
    switches integer NOT NULL DEFAULT 0 CHECK (switches >= 0),
    resets integer NOT NULL DEFAULT 0 CHECK (resets >= 0)
);
CREATE INDEX demo_session_expiration ON cityfix_demo.sessions (expires_at, id) WHERE closed_at IS NULL;
CREATE INDEX demo_session_closure ON cityfix_demo.sessions (closed_at, id) WHERE closed_at IS NOT NULL;

CREATE TABLE cityfix_demo.actors (
    session_id uuid NOT NULL REFERENCES cityfix_demo.sessions ON DELETE CASCADE,
    id integer NOT NULL CHECK (id BETWEEN 1 AND 4),
    PRIMARY KEY (session_id, id)
);

CREATE TABLE cityfix_demo.categories (
    session_id uuid NOT NULL REFERENCES cityfix_demo.sessions ON DELETE CASCADE,
    id text NOT NULL CHECK (id IN ('ALUMBRADO', 'PAVIMENTO', 'LIMPIEZA', 'VERDES', 'SENALIZACION', 'OTROS')),
    enabled boolean NOT NULL DEFAULT true,
    PRIMARY KEY (session_id, id)
);

CREATE TABLE cityfix_demo.claims (
    session_id uuid NOT NULL REFERENCES cityfix_demo.sessions ON DELETE CASCADE,
    id uuid NOT NULL,
    author_id integer NOT NULL,
    category_id text NOT NULL,
    template_id text NOT NULL,
    location_id text NOT NULL CHECK (location_id IN ('NORTE', 'SUR', 'OESTE')),
    status text NOT NULL CHECK (status IN ('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'RECHAZADO')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    version bigint NOT NULL DEFAULT 0 CHECK (version >= 0),
    PRIMARY KEY (session_id, id),
    CHECK ((category_id, template_id) IN (
        ('ALUMBRADO', 'LUMINARIA'), ('PAVIMENTO', 'BACHE'), ('PAVIMENTO', 'VEREDA'),
        ('LIMPIEZA', 'RESIDUOS'), ('VERDES', 'PLAZA'), ('SENALIZACION', 'CARTEL'), ('OTROS', 'SUMIDERO')
    )),
    FOREIGN KEY (session_id, author_id) REFERENCES cityfix_demo.actors ON DELETE CASCADE,
    FOREIGN KEY (session_id, category_id) REFERENCES cityfix_demo.categories ON DELETE CASCADE
);
CREATE INDEX demo_claim_author ON cityfix_demo.claims (session_id, author_id);
CREATE INDEX demo_claim_category ON cityfix_demo.claims (session_id, category_id);

CREATE TABLE cityfix_demo.comments (
    session_id uuid NOT NULL,
    id bigint GENERATED ALWAYS AS IDENTITY,
    claim_id uuid NOT NULL,
    actor_id integer NOT NULL,
    preset text NOT NULL CHECK (preset IN ('CONFIRMO', 'GRACIAS', 'PERSISTE')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (session_id, id),
    FOREIGN KEY (session_id, claim_id) REFERENCES cityfix_demo.claims ON DELETE CASCADE,
    FOREIGN KEY (session_id, actor_id) REFERENCES cityfix_demo.actors ON DELETE CASCADE
);
CREATE INDEX demo_comment_claim ON cityfix_demo.comments (session_id, claim_id);

CREATE TABLE cityfix_demo.reactions (
    session_id uuid NOT NULL,
    claim_id uuid NOT NULL,
    actor_id integer NOT NULL,
    PRIMARY KEY (session_id, claim_id, actor_id),
    FOREIGN KEY (session_id, claim_id) REFERENCES cityfix_demo.claims ON DELETE CASCADE,
    FOREIGN KEY (session_id, actor_id) REFERENCES cityfix_demo.actors ON DELETE CASCADE
);

CREATE TABLE cityfix_demo.history (
    session_id uuid NOT NULL,
    id bigint GENERATED ALWAYS AS IDENTITY,
    claim_id uuid NOT NULL,
    actor_id integer NOT NULL,
    previous_status text NOT NULL CHECK (previous_status IN ('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'RECHAZADO')),
    status text NOT NULL CHECK (status IN ('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'RECHAZADO')),
    observation text NOT NULL CHECK (observation IN ('REVISION', 'INTERVENCION', 'VERIFICACION', 'DERIVACION')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (session_id, id),
    FOREIGN KEY (session_id, claim_id) REFERENCES cityfix_demo.claims ON DELETE CASCADE,
    FOREIGN KEY (session_id, actor_id) REFERENCES cityfix_demo.actors ON DELETE CASCADE
);
CREATE INDEX demo_history_claim ON cityfix_demo.history (session_id, claim_id);

CREATE TABLE cityfix_demo.notifications (
    session_id uuid NOT NULL,
    id bigint GENERATED ALWAYS AS IDENTITY,
    claim_id uuid NOT NULL,
    recipient_id integer NOT NULL,
    status text NOT NULL CHECK (status IN ('PENDIENTE', 'EN_PROCESO', 'RESUELTO', 'RECHAZADO')),
    is_read boolean NOT NULL DEFAULT false,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (session_id, id),
    FOREIGN KEY (session_id, claim_id) REFERENCES cityfix_demo.claims ON DELETE CASCADE,
    FOREIGN KEY (session_id, recipient_id) REFERENCES cityfix_demo.actors ON DELETE CASCADE
);
CREATE INDEX demo_notification_claim ON cityfix_demo.notifications (session_id, claim_id);
CREATE INDEX demo_notification_recipient ON cityfix_demo.notifications (session_id, recipient_id);
