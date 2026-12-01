CREATE TABLE inventory_items (
    item_id VARCHAR(64) PRIMARY KEY,
    description VARCHAR(200) NOT NULL,
    stock_count INTEGER NOT NULL CHECK (stock_count >= 0),
    low_stock_threshold INTEGER NOT NULL CHECK (low_stock_threshold >= 0),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE device_sequences (
    device_id VARCHAR(64) PRIMARY KEY,
    last_sequence BIGINT NOT NULL CHECK (last_sequence >= 0)
);

CREATE TABLE telemetry_events (
    device_id VARCHAR(64) NOT NULL,
    event_id VARCHAR(100) NOT NULL,
    sequence_number BIGINT NOT NULL CHECK (sequence_number > 0),
    item_id VARCHAR(64) NOT NULL REFERENCES inventory_items (item_id),
    dispense_count INTEGER NOT NULL CHECK (dispense_count >= 0),
    received_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (device_id, event_id),
    CONSTRAINT uq_device_sequence UNIQUE (device_id, sequence_number)
);

CREATE TABLE stock_movements (
    id UUID PRIMARY KEY,
    device_id VARCHAR(64) NOT NULL,
    event_id VARCHAR(100) NOT NULL,
    item_id VARCHAR(64) NOT NULL REFERENCES inventory_items (item_id),
    delta INTEGER NOT NULL,
    remaining_stock INTEGER NOT NULL CHECK (remaining_stock >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stock_movement_event UNIQUE (device_id, event_id),
    CONSTRAINT fk_movement_telemetry FOREIGN KEY (device_id, event_id)
        REFERENCES telemetry_events (device_id, event_id)
);

INSERT INTO inventory_items (item_id, description, stock_count, low_stock_threshold)
VALUES ('item-01', 'Synthetic snack product', 10, 2);
