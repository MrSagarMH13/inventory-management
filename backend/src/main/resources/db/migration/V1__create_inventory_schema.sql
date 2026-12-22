-- Import batches: one row per successfully processed file. The checksum is unique so the
-- same file can never be processed twice, even under concurrent uploads.
CREATE SEQUENCE import_batch_seq START WITH 1 INCREMENT BY 1;

CREATE TABLE import_batch (
    id           BIGINT                   NOT NULL PRIMARY KEY,
    file_name    VARCHAR(255)             NOT NULL,
    checksum     VARCHAR(64)              NOT NULL,
    file_size    BIGINT                   NOT NULL,
    row_count    INTEGER                  NOT NULL,
    imported_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_import_batch_checksum UNIQUE (checksum)
);

-- Products: SKU + purchase date is the natural key required by the specification.
CREATE SEQUENCE product_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE product (
    id              BIGINT                   NOT NULL PRIMARY KEY,
    sku             VARCHAR(50)              NOT NULL,
    name            VARCHAR(255)             NOT NULL,
    category        VARCHAR(100)             NOT NULL,
    purchase_date   DATE                     NOT NULL,
    unit_price      NUMERIC(14, 2)           NOT NULL,
    quantity        INTEGER                  NOT NULL,
    import_batch_id BIGINT                   NOT NULL,
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_product_sku_purchase_date UNIQUE (sku, purchase_date),
    CONSTRAINT fk_product_import_batch FOREIGN KEY (import_batch_id) REFERENCES import_batch (id),
    CONSTRAINT ck_product_unit_price CHECK (unit_price > 0),
    CONSTRAINT ck_product_quantity CHECK (quantity >= 0)
);

CREATE INDEX idx_product_purchase_date ON product (purchase_date);
CREATE INDEX idx_product_category ON product (category);
CREATE INDEX idx_product_import_batch ON product (import_batch_id);
