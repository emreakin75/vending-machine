--liquibase formatted sql

--changeset vending:002-idempotency
CREATE TABLE idempotency_request (
    id UUID PRIMARY KEY,
    idempotency_key UUID NOT NULL,
    machine_id UUID NOT NULL,
    transaction_id UUID,
    operation VARCHAR(40) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_status INTEGER NOT NULL,
    response_body JSONB NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT fk_idempotency_machine FOREIGN KEY (machine_id) REFERENCES vending_machine(id),
    CONSTRAINT uk_idempotency_scope UNIQUE (idempotency_key, machine_id, transaction_id, operation)
);

CREATE INDEX idx_idempotency_created_at ON idempotency_request(created_at);
