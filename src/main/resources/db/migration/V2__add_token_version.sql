-- Add token_version so changing a password or deactivating a user invalidates previously issued JWTs.
ALTER TABLE users
    ADD COLUMN token_version INTEGER NOT NULL DEFAULT 0;
