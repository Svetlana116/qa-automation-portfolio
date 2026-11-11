CREATE TABLE IF NOT EXISTS tax_rate (
    region       VARCHAR(8)    PRIMARY KEY,
    rate_percent NUMERIC(5, 2) NOT NULL CHECK (rate_percent >= 0)
);

CREATE TABLE IF NOT EXISTS promo_code (
    code         VARCHAR(32)    PRIMARY KEY,
    kind         VARCHAR(8)     NOT NULL CHECK (kind IN ('PERCENT', 'FIXED')),
    amount       NUMERIC(12, 2) NOT NULL CHECK (amount >= 0),
    min_subtotal NUMERIC(12, 2) NOT NULL DEFAULT 0,
    valid_from   DATE           NOT NULL,
    valid_until  DATE           NOT NULL
);
