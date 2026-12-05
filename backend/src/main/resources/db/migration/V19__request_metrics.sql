CREATE TABLE request_metrics (
    id UUID NOT NULL,
    method VARCHAR(10) NOT NULL,
    path_pattern VARCHAR(255) NOT NULL,
    status_code INTEGER NOT NULL,
    duration_ms INTEGER NOT NULL,
    user_id UUID,
    country VARCHAR(100),
    city VARCHAR(100),
    location_source VARCHAR(32) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    PRIMARY KEY (id),
    FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE SET NULL
);

CREATE INDEX idx_request_metrics_created_at ON request_metrics (created_at);
CREATE INDEX idx_request_metrics_path_created ON request_metrics (path_pattern, created_at);
CREATE INDEX idx_request_metrics_country_created ON request_metrics (country, created_at);
CREATE INDEX idx_request_metrics_user_created ON request_metrics (user_id, created_at);
