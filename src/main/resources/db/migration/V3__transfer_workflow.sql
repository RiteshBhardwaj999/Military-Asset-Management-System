-- Add approval workflow columns to transfers (REQUESTED -> APPROVED -> RECEIVED, plus REJECTED / CANCELLED).
-- Existing rows represent completed historical transfers and are backfilled as RECEIVED so balances stay unchanged.
ALTER TABLE transfers
    ADD COLUMN status           VARCHAR(20)  NOT NULL DEFAULT 'RECEIVED'
        CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED', 'CANCELLED', 'RECEIVED')),
    ADD COLUMN approved_by      BIGINT REFERENCES users (id),
    ADD COLUMN approved_at      TIMESTAMPTZ,
    ADD COLUMN approved_date    DATE,
    ADD COLUMN received_by      BIGINT REFERENCES users (id),
    ADD COLUMN received_at      TIMESTAMPTZ,
    ADD COLUMN received_date    DATE,
    ADD COLUMN rejection_reason VARCHAR(300);

UPDATE transfers
SET approved_by   = created_by,
    approved_at   = created_at,
    approved_date = transfer_date,
    received_by   = created_by,
    received_at   = created_at,
    received_date = transfer_date
WHERE status = 'RECEIVED';

-- New transfers default to REQUESTED when inserted without an explicit status
ALTER TABLE transfers
    ALTER COLUMN status SET DEFAULT 'REQUESTED';

CREATE INDEX idx_transfers_status ON transfers (status);
CREATE INDEX idx_transfers_from_approved ON transfers (from_base_id, equipment_type_id, approved_date);
CREATE INDEX idx_transfers_to_received ON transfers (to_base_id, equipment_type_id, received_date);
