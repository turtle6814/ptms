ALTER TABLE users
    ADD COLUMN country VARCHAR(100),
    ADD COLUMN city VARCHAR(100),
    ADD COLUMN last_active_at TIMESTAMP(6);

CREATE INDEX idx_users_last_active_at ON users (last_active_at);
CREATE INDEX idx_users_country ON users (country);
