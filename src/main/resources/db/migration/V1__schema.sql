CREATE TABLE customer (
    id   BIGSERIAL PRIMARY KEY,
    name VARCHAR(200) NOT NULL
);

CREATE TABLE bank_transaction (
    id               BIGSERIAL PRIMARY KEY,
    customer_id      BIGINT         NOT NULL REFERENCES customer (id),
    payment_type     VARCHAR(20)    NOT NULL,
    amount           NUMERIC(19, 2) NOT NULL,
    transaction_date DATE           NOT NULL,
    CONSTRAINT ck_transaction_amount_positive CHECK (amount > 0),
    CONSTRAINT ck_transaction_type CHECK (payment_type IN ('WIRE', 'CHEQUE', 'ACH'))
);

CREATE INDEX idx_transaction_customer_date
    ON bank_transaction (customer_id, transaction_date);

CREATE TABLE price (
    id             BIGSERIAL PRIMARY KEY,
    fee_type       VARCHAR(20)    NOT NULL,
    amount         NUMERIC(19, 2) NOT NULL,
    effective_from DATE           NOT NULL,
    CONSTRAINT ck_price_amount_non_negative CHECK (amount >= 0),
    CONSTRAINT ck_price_type CHECK (fee_type IN ('WIRE', 'CHEQUE', 'ACH', 'MONTHLY')),
    CONSTRAINT uk_price_type_effective UNIQUE (fee_type, effective_from)
);

CREATE TABLE credit_rate (
    id             BIGSERIAL PRIMARY KEY,
    annual_rate    NUMERIC(12, 8) NOT NULL,
    effective_from DATE           NOT NULL,
    CONSTRAINT ck_credit_rate_non_negative CHECK (annual_rate >= 0),
    CONSTRAINT uk_credit_rate_effective UNIQUE (effective_from)
);

CREATE TABLE average_balance (
    id              BIGSERIAL PRIMARY KEY,
    customer_id     BIGINT         NOT NULL REFERENCES customer (id),
    month_start     DATE           NOT NULL,
    average_balance NUMERIC(19, 2) NOT NULL,
    CONSTRAINT ck_balance_non_negative CHECK (average_balance >= 0),
    CONSTRAINT uk_balance_customer_month UNIQUE (customer_id, month_start)
);

CREATE TABLE invoice (
    id            BIGSERIAL PRIMARY KEY,
    customer_id   BIGINT                   NOT NULL REFERENCES customer (id),
    month_start   DATE                     NOT NULL,
    gross_amount  NUMERIC(19, 2)           NOT NULL,
    credit_amount NUMERIC(19, 2)           NOT NULL,
    amount_due    NUMERIC(19, 2)           NOT NULL,
    created_at    TIMESTAMP(6) WITH TIME ZONE NOT NULL,
    CONSTRAINT ck_invoice_due_non_negative CHECK (amount_due >= 0),
    CONSTRAINT uk_invoice_customer_month UNIQUE (customer_id, month_start)
);

CREATE TABLE invoice_line (
    id          BIGSERIAL PRIMARY KEY,
    invoice_id  BIGINT         NOT NULL REFERENCES invoice (id),
    line_number INTEGER        NOT NULL,
    description VARCHAR(200)   NOT NULL,
    quantity    INTEGER        NOT NULL,
    unit_price  NUMERIC(19, 2) NOT NULL,
    line_total  NUMERIC(19, 2) NOT NULL,
    CONSTRAINT uk_invoice_line_number UNIQUE (invoice_id, line_number)
);

CREATE INDEX idx_invoice_line_invoice ON invoice_line (invoice_id);
