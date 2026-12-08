CREATE TABLE low_stock_checks (
    event_id BIGINT PRIMARY KEY REFERENCES events (id)
);
