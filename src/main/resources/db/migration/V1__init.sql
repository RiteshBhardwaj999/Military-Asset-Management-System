-- =====================================================================
-- Military Asset Management System - initial schema
-- Every stock change is an immutable, dated row in one of the movement
-- tables (purchases, transfers, assignments, expenditures). Balances are
-- derived from these rows, so history can always be replayed and audited.
-- =====================================================================

CREATE TABLE bases (
    id          BIGSERIAL PRIMARY KEY,
    code        VARCHAR(20)  NOT NULL UNIQUE,
    name        VARCHAR(120) NOT NULL UNIQUE,
    location    VARCHAR(200),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE equipment_types (
    id          BIGSERIAL PRIMARY KEY,
    name        VARCHAR(120) NOT NULL UNIQUE,
    category    VARCHAR(30)  NOT NULL CHECK (category IN ('WEAPON', 'VEHICLE', 'AMMUNITION', 'EQUIPMENT')),
    unit        VARCHAR(30)  NOT NULL DEFAULT 'unit',
    description VARCHAR(500),
    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now()
);

CREATE TABLE users (
    id            BIGSERIAL PRIMARY KEY,
    username      VARCHAR(60)  NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(120) NOT NULL,
    role          VARCHAR(30)  NOT NULL CHECK (role IN ('ADMIN', 'BASE_COMMANDER', 'LOGISTICS_OFFICER')),
    base_id       BIGINT REFERENCES bases (id),
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    -- non-admin users must belong to a base
    CONSTRAINT chk_users_base CHECK (role = 'ADMIN' OR base_id IS NOT NULL)
);

CREATE TABLE purchases (
    id                BIGSERIAL PRIMARY KEY,
    base_id           BIGINT        NOT NULL REFERENCES bases (id),
    equipment_type_id BIGINT        NOT NULL REFERENCES equipment_types (id),
    quantity          INTEGER       NOT NULL CHECK (quantity > 0),
    unit_cost         NUMERIC(14,2) CHECK (unit_cost IS NULL OR unit_cost >= 0),
    supplier          VARCHAR(150),
    reference_no      VARCHAR(60),
    purchase_date     DATE          NOT NULL,
    remarks           VARCHAR(500),
    created_by        BIGINT        NOT NULL REFERENCES users (id),
    created_at        TIMESTAMPTZ   NOT NULL DEFAULT now()
);
CREATE INDEX idx_purchases_base_eq_date ON purchases (base_id, equipment_type_id, purchase_date);
CREATE INDEX idx_purchases_date ON purchases (purchase_date);

CREATE TABLE transfers (
    id                BIGSERIAL PRIMARY KEY,
    from_base_id      BIGINT      NOT NULL REFERENCES bases (id),
    to_base_id        BIGINT      NOT NULL REFERENCES bases (id),
    equipment_type_id BIGINT      NOT NULL REFERENCES equipment_types (id),
    quantity          INTEGER     NOT NULL CHECK (quantity > 0),
    transfer_date     DATE        NOT NULL,
    reference_no      VARCHAR(60),
    remarks           VARCHAR(500),
    created_by        BIGINT      NOT NULL REFERENCES users (id),
    created_at        TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT chk_transfers_distinct_bases CHECK (from_base_id <> to_base_id)
);
CREATE INDEX idx_transfers_from ON transfers (from_base_id, equipment_type_id, transfer_date);
CREATE INDEX idx_transfers_to ON transfers (to_base_id, equipment_type_id, transfer_date);

CREATE TABLE assignments (
    id                BIGSERIAL PRIMARY KEY,
    base_id           BIGINT       NOT NULL REFERENCES bases (id),
    equipment_type_id BIGINT       NOT NULL REFERENCES equipment_types (id),
    quantity          INTEGER      NOT NULL CHECK (quantity > 0),
    personnel_name    VARCHAR(120) NOT NULL,
    personnel_id      VARCHAR(40)  NOT NULL,
    unit_name         VARCHAR(120),
    assigned_date     DATE         NOT NULL,
    status            VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RETURNED')),
    returned_date     DATE,
    remarks           VARCHAR(500),
    created_by        BIGINT       NOT NULL REFERENCES users (id),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT chk_assignments_return CHECK (
        (status = 'ACTIVE' AND returned_date IS NULL) OR
        (status = 'RETURNED' AND returned_date IS NOT NULL AND returned_date >= assigned_date))
);
CREATE INDEX idx_assignments_base_eq_date ON assignments (base_id, equipment_type_id, assigned_date);
CREATE INDEX idx_assignments_returned ON assignments (base_id, equipment_type_id, returned_date);

CREATE TABLE expenditures (
    id                BIGSERIAL PRIMARY KEY,
    base_id           BIGINT       NOT NULL REFERENCES bases (id),
    equipment_type_id BIGINT       NOT NULL REFERENCES equipment_types (id),
    quantity          INTEGER      NOT NULL CHECK (quantity > 0),
    expended_date     DATE         NOT NULL,
    reason            VARCHAR(200) NOT NULL,
    remarks           VARCHAR(500),
    created_by        BIGINT       NOT NULL REFERENCES users (id),
    created_at        TIMESTAMPTZ  NOT NULL DEFAULT now()
);
CREATE INDEX idx_expenditures_base_eq_date ON expenditures (base_id, equipment_type_id, expended_date);

-- Append-only audit trail (no FK on user so entries survive user changes)
CREATE TABLE audit_logs (
    id           BIGSERIAL PRIMARY KEY,
    occurred_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),
    username     VARCHAR(60),
    role         VARCHAR(30),
    action       VARCHAR(60)  NOT NULL,
    entity_type  VARCHAR(60),
    entity_id    BIGINT,
    http_method  VARCHAR(10),
    path         VARCHAR(300),
    status_code  INTEGER,
    duration_ms  BIGINT,
    ip_address   VARCHAR(64),
    details      TEXT
);
CREATE INDEX idx_audit_occurred ON audit_logs (occurred_at DESC);
CREATE INDEX idx_audit_user ON audit_logs (username);
CREATE INDEX idx_audit_action ON audit_logs (action);
