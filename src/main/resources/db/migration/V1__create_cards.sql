CREATE TABLE cards (
    id            BIGINT IDENTITY(1,1) NOT NULL CONSTRAINT pk_cards PRIMARY KEY,
    masked_number VARCHAR(19)   NOT NULL,
    holder_name   NVARCHAR(100) NOT NULL,
    credit_limit  DECIMAL(15,2) NOT NULL,
    currency      VARCHAR(3)    NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    version       BIGINT        NOT NULL CONSTRAINT df_cards_version DEFAULT 0,
    created_at    DATETIME2(6)  NOT NULL,
    updated_at    DATETIME2(6)  NOT NULL,
    CONSTRAINT ck_cards_status CHECK (status IN ('ACTIVE', 'BLOCKED', 'CLOSED')),
    CONSTRAINT ck_cards_credit_limit CHECK (credit_limit >= 0)
);

CREATE INDEX ix_cards_holder_name ON cards (holder_name);
